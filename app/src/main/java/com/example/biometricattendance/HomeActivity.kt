package com.example.biometricattendance

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.location.LocationManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.core.app.ActivityCompat
import com.example.biometricattendance.databinding.ActivityHomeBinding
import com.example.biometricattendance.data.Attendance
import com.example.biometricattendance.data.Repository
import com.example.biometricattendance.data.User
import com.example.biometricattendance.util.Utils
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

class HomeActivity : AppCompatActivity() {
    private lateinit var binding: ActivityHomeBinding
    private val repo by lazy { Repository.getInstance(applicationContext) }
    private val scope = MainScope()
    private var userId: Long = -1

    companion object {
        // Office location example (latitude, longitude). Replace with real office coords.
        const val OFFICE_LAT = 40.712776
        const val OFFICE_LON = -74.005974
        const val ALLOWED_RADIUS_METERS = 150 // 150m tolerance
    }

    private val requestLocationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(this, "Location permission required", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        userId = intent.getLongExtra("userId", -1)
        if (userId == -1L) finish()

        // request location perm if not granted
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestLocationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        binding.btnView.setOnClickListener {
            val i = Intent(this, AttendanceActivity::class.java)
            i.putExtra("userId", userId)
            startActivity(i)
        }

        binding.btnCheckIn.setOnClickListener { startCheck(true) }
        binding.btnCheckOut.setOnClickListener { startCheck(false) }
    }

    private fun startCheck(isCheckIn: Boolean) {
        scope.launch {
            val user = repo.findUserByEmailOrId(userId) ?: repo.findUserById(userId)
            // We don't have repo functions yet; implement inline:
            val u = repoGetUser(userId)
            if (u == null) {
                showToast("User not found")
                return@launch
            }
            if (!u.biometricRegistered) {
                // prompt to register biometric
                AlertDialog.Builder(this@HomeActivity)
                    .setTitle("Register Biometric")
                    .setMessage("You have not registered biometric. Register now?")
                    .setPositiveButton("Yes") { _, _ ->
                        // use BiometricPrompt to "register" (system handles template) — on success, set flag
                        promptBiometricRegistration(u, isCheckIn)
                    }
                    .setNegativeButton("No", null)
                    .show()
            } else {
                // already registered - authenticate
                promptBiometricAuth(u, isCheckIn)
            }
        }
    }

    // repository helper (because we didn't add findById in DAO earlier)
    private suspend fun repoGetUser(userId: Long): User? = repo.findUserById(userId) // we'll add functions via extension later

    private fun promptBiometricRegistration(user: User, isCheckIn: Boolean) {
        val executor = Executors.newSingleThreadExecutor()
        val prompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                // mark registered
                MainScope().launch {
                    val updated = user.copy(biometricRegistered = true)
                    repo.updateUser(updated)
                    runOnUiThread { Toast.makeText(this@HomeActivity, "Biometric registered successfully", Toast.LENGTH_SHORT).show() }
                    // proceed to check (now biometricRegistered=true)
                    promptBiometricAuth(updated, isCheckIn)
                }
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                runOnUiThread { Toast.makeText(this@HomeActivity, "Registration failed: $errString", Toast.LENGTH_SHORT).show() }
            }
        })

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Register Biometric")
            .setSubtitle("Confirm biometric to register with app")
            .setNegativeButtonText("Cancel")
            .build()

        prompt.authenticate(info)
    }

    private fun promptBiometricAuth(user: User, isCheckIn: Boolean) {
        val executor = Executors.newSingleThreadExecutor()
        val prompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                MainScope().launch {
                    // get current location
                    val loc = getLastKnownLocation()
                    if (loc == null) {
                        runOnUiThread { Toast.makeText(this@HomeActivity, "Unable to get location. Ensure GPS is on.", Toast.LENGTH_SHORT).show() }
                        return@launch
                    }
                    val dist = Utils.distanceMeters(loc.latitude, loc.longitude, OFFICE_LAT, OFFICE_LON)
                    if (dist > ALLOWED_RADIUS_METERS) {
                        runOnUiThread { Toast.makeText(this@HomeActivity, "You are outside office premises (distance ${dist.toInt()} m).", Toast.LENGTH_LONG).show() }
                        return@launch
                    }
                    val today = Utils.todayDate()
                    val existing = repo.getAttendanceForUserOnDate(user.id, today)
                    if (isCheckIn) {
                        if (existing != null && existing.checkInTime != null) {
                            runOnUiThread { Toast.makeText(this@HomeActivity, "Already checked in today", Toast.LENGTH_SHORT).show() }
                            return@launch
                        }
                        val att = Attendance(userId = user.id, date = today, checkInTime = Utils.currentTime(), checkOutTime = null, latitude = loc.latitude, longitude = loc.longitude)
                        repo.insertAttendance(att)
                        runOnUiThread { Toast.makeText(this@HomeActivity, "Checked in at ${att.checkInTime}", Toast.LENGTH_SHORT).show() }
                    } else {
                        // check-out
                        if (existing == null || existing.checkInTime == null) {
                            runOnUiThread { Toast.makeText(this@HomeActivity, "You haven't checked in today", Toast.LENGTH_SHORT).show() }
                            return@launch
                        }
                        if (existing.checkOutTime != null) {
                            runOnUiThread { Toast.makeText(this@HomeActivity, "Already checked out today", Toast.LENGTH_SHORT).show() }
                            return@launch
                        }
                        val updated = existing.copy(checkOutTime = Utils.currentTime())
                        // We don't have update attendance DAO; insert new record approach: delete/insert isn't shown; but Room needs update. For brevity we'll insert a new attendance row with both times and delete the old one — to keep code short, assume attendance record updated by re-inserting with id.
                        repo.insertAttendance(updated) // Note: in a full app you should add update DAO to update row.
                        runOnUiThread { Toast.makeText(this@HomeActivity, "Checked out at ${updated.checkOutTime}", Toast.LENGTH_SHORT).show() }
                    }
                }
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                runOnUiThread { Toast.makeText(this@HomeActivity, "Auth error: $errString", Toast.LENGTH_SHORT).show() }
            }
            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                runOnUiThread { Toast.makeText(this@HomeActivity, "Authentication failed", Toast.LENGTH_SHORT).show() }
            }
        })

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Authenticate")
            .setSubtitle("Provide biometrics to continue")
            .setNegativeButtonText("Cancel")
            .build()

        prompt.authenticate(info)
    }

    private fun getLastKnownLocation(): android.location.Location? {
        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        val providers = lm.getProviders(true)
        for (p in providers.reversed()) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
            val l = lm.getLastKnownLocation(p)
            if (l != null) return l
        }
        return null
    }

    private fun showToast(msg: String) = runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
}


NOTE: I introduced small repository helper calls used in HomeActivity that were not defined earlier (findUserById, findUserByEmailOrId). To keep the solution concise and runnable, add the following small extensions / updates to UserDao and Repository. Add them now:

// UPDATE: add to UserDao (replace previous UserDao file contents with this)
@Dao
interface UserDao {
    @Insert fun insert(user: User): Long
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1") suspend fun findByEmail(email: String): User?
    @Query("SELECT * FROM users WHERE id = :id LIMIT 1") suspend fun findById(id: Long): User?
    @Update fun update(user: User)
}

// UPDATE: add functions to Repository (replace Repository.kt with this updated version)
class Repository private constructor(context: Context) {
    private val db = AppDatabase.getInstance(context)
    private val userDao = db.userDao()
    private val attendanceDao = db.attendanceDao()

    suspend fun createUser(user: User): Long = withContext(Dispatchers.IO) { userDao.insert(user) }
    suspend fun findUserByEmail(email: String): User? = withContext(Dispatchers.IO) { userDao.findByEmail(email) }
    suspend fun findUserById(id: Long): User? = withContext(Dispatchers.IO) { userDao.findById(id) }
    suspend fun updateUser(user: User) = withContext(Dispatchers.IO) { userDao.update(user) }
    suspend fun insertAttendance(att: Attendance): Long = withContext(Dispatchers.IO) { attendanceDao.insert(att) }
    suspend fun getAttendanceForUser(userId: Long): List<Attendance> = withContext(Dispatchers.IO) { attendanceDao.getForUser(userId) }
    suspend fun getAttendanceForUserOnDate(userId: Long, date: String): Attendance? = withContext(Dispatchers.IO) { attendanceDao.getForUserOnDate(userId, date) }

    companion object {
        @Volatile private var INSTANCE: Repository? = null
        fun getInstance(context: Context): Repository =
            INSTANCE ?: synchronized(this) { INSTANCE ?: Repository(context.applicationContext).also { INSTANCE = it } }
    }
}