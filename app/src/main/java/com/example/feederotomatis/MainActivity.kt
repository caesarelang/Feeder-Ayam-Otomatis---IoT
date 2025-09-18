package com.example.feederotomatis

import android.animation.ObjectAnimator
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.FirebaseApp
import com.google.firebase.database.*
import java.text.SimpleDateFormat
import java.util.*

data class MachineStatus(
    val on: Boolean = false,
    val lastUpdate: Long = System.currentTimeMillis(),
    val speed: Int = 2  // Default speed level 2
)

data class Schedule(
    val id: String = "",
    val hour: Int = 0,
    val minute: Int = 0,
    val enabled: Boolean = true
)

class MainActivity : AppCompatActivity() {

    private lateinit var database: DatabaseReference
    private lateinit var statusCard: CardView
    private lateinit var statusIcon: ImageView
    private lateinit var statusText: TextView
    private lateinit var statusTime: TextView
    private lateinit var btnTurnOn: Button
    private lateinit var fabAddSchedule: FloatingActionButton
    private lateinit var schedulesRecyclerView: RecyclerView
    private lateinit var scheduleAdapter: ScheduleAdapter

    // Speed control views
    private lateinit var speedCard: CardView
    private lateinit var speedText: TextView
    private lateinit var speedIndicator: TextView
    private lateinit var btnSpeedDown: Button
    private lateinit var btnSpeedUp: Button

    private var currentMachineStatus = MachineStatus()
    private val schedulesList = mutableListOf<Schedule>()
    private val handler = Handler(Looper.getMainLooper())
    private var statusCheckRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Initialize Firebase
        FirebaseApp.initializeApp(this)
        database = FirebaseDatabase.getInstance().reference

        initViews()
        setupRecyclerView()
        setupListeners()

        // Monitor machine status
        monitorMachineStatus()
        loadSchedules()

        // Start status checking
        startStatusCheck()
    }

    private fun initViews() {
        statusCard = findViewById(R.id.statusCard)
        statusIcon = findViewById(R.id.statusIcon)
        statusText = findViewById(R.id.statusText)
        statusTime = findViewById(R.id.statusTime)
        btnTurnOn = findViewById(R.id.btnTurnOn)
        fabAddSchedule = findViewById(R.id.fabAddSchedule)
        schedulesRecyclerView = findViewById(R.id.schedulesRecyclerView)

        // Speed control views
        speedCard = findViewById(R.id.speedCard)
        speedText = findViewById(R.id.speedText)
        speedIndicator = findViewById(R.id.speedIndicator)
        btnSpeedDown = findViewById(R.id.btnSpeedDown)
        btnSpeedUp = findViewById(R.id.btnSpeedUp)
    }

    private fun setupRecyclerView() {
        scheduleAdapter = ScheduleAdapter(schedulesList) { schedule ->
            deleteSchedule(schedule)
        }
        schedulesRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = scheduleAdapter
        }
    }

    private fun setupListeners() {
        btnTurnOn.setOnClickListener {
            if (!currentMachineStatus.on) {
                turnOnMachine()
            }
        }

        fabAddSchedule.setOnClickListener {
            showAddScheduleDialog()
        }

        // Speed control listeners
        btnSpeedDown.setOnClickListener {
            changeSpeed(-1)
        }

        btnSpeedUp.setOnClickListener {
            changeSpeed(1)
        }
    }

    private fun changeSpeed(delta: Int) {
        val newSpeed = (currentMachineStatus.speed + delta).coerceIn(1, 3)

        if (newSpeed != currentMachineStatus.speed) {
            val updatedStatus = currentMachineStatus.copy(
                speed = newSpeed,
                lastUpdate = System.currentTimeMillis()
            )

            database.child("machine_status")
                .setValue(updatedStatus)
                .addOnSuccessListener {
                    val speedName = when (newSpeed) {
                        1 -> "Slow"
                        2 -> "Normal"
                        3 -> "Fast"
                        else -> "Normal"
                    }
                    Toast.makeText(this, "Speed changed to $speedName", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Failed to change speed", Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun updateSpeedUI() {
        val speedName = when (currentMachineStatus.speed) {
            1 -> "SLOW"
            2 -> "NORMAL"
            3 -> "FAST"
            else -> "NORMAL"
        }

        val speedColor = when (currentMachineStatus.speed) {
            1 -> ContextCompat.getColor(this, android.R.color.holo_blue_light)
            2 -> ContextCompat.getColor(this, android.R.color.holo_green_light)
            3 -> ContextCompat.getColor(this, android.R.color.holo_red_light)
            else -> ContextCompat.getColor(this, android.R.color.holo_green_light)
        }

        speedText.text = speedName
        speedText.setTextColor(speedColor)

        // Update speed indicator with visual representation
        val speedBars = when (currentMachineStatus.speed) {
            1 -> "▮▯▯"
            2 -> "▮▮▯"
            3 -> "▮▮▮"
            else -> "▮▮▯"
        }
        speedIndicator.text = speedBars
        speedIndicator.setTextColor(speedColor)

        // Update button states
        btnSpeedDown.isEnabled = currentMachineStatus.speed > 1
        btnSpeedUp.isEnabled = currentMachineStatus.speed < 3

        btnSpeedDown.alpha = if (currentMachineStatus.speed > 1) 1.0f else 0.5f
        btnSpeedUp.alpha = if (currentMachineStatus.speed < 3) 1.0f else 0.5f
    }

    private fun turnOnMachine() {
        // Trigger machine ON - machine will handle turning itself OFF
        val status = MachineStatus(
            on = true,
            lastUpdate = System.currentTimeMillis(),
            speed = currentMachineStatus.speed  // Preserve current speed
        )

        database.child("machine_status")
            .setValue(status)
            .addOnSuccessListener {
                Toast.makeText(this, "Machine Activated", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to activate machine", Toast.LENGTH_SHORT).show()
            }
    }

    private fun monitorMachineStatus() {
        database.child("machine_status").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                snapshot.getValue(MachineStatus::class.java)?.let { status ->
                    currentMachineStatus = status
                    updateMachineStatusUI()
                    updateSpeedUI()
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@MainActivity, "Connection Error", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun updateMachineStatusUI() {
        if (currentMachineStatus.on) {
            // Machine ON - show running state
            statusIcon.setImageResource(R.drawable.ic_power_on)
            statusText.text = "SYSTEM ONLINE"
            statusText.setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_light))
            statusCard.setCardBackgroundColor(ContextCompat.getColor(this, android.R.color.holo_green_dark))

            // Disable turn on button
            btnTurnOn.isEnabled = false
            btnTurnOn.alpha = 0.5f
            btnTurnOn.text = "RUNNING..."

            // Disable speed controls when running
            btnSpeedDown.isEnabled = false
            btnSpeedUp.isEnabled = false
            btnSpeedDown.alpha = 0.5f
            btnSpeedUp.alpha = 0.5f

            // Start pulse animation
            startPulseAnimation(statusIcon)

        } else {
            // Machine OFF - show ready state
            statusIcon.setImageResource(R.drawable.ic_power_off)
            statusText.text = "SYSTEM READY"
            statusText.setTextColor(ContextCompat.getColor(this, android.R.color.white))
            statusCard.setCardBackgroundColor(ContextCompat.getColor(this, android.R.color.darker_gray))

            // Enable turn on button
            btnTurnOn.isEnabled = true
            btnTurnOn.alpha = 1.0f
            btnTurnOn.text = "ACTIVATE"

            // Enable speed controls when not running
            updateSpeedUI()

            // Stop animations
            statusIcon.clearAnimation()
        }

        // Update timestamp
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        statusTime.text = "Last Update: ${timeFormat.format(Date(currentMachineStatus.lastUpdate))}"
    }

    private fun startPulseAnimation(view: View) {
        val pulseAnimation = ObjectAnimator.ofFloat(view, "alpha", 0.7f, 1.0f)
        pulseAnimation.duration = 1000
        pulseAnimation.repeatMode = ObjectAnimator.REVERSE
        pulseAnimation.repeatCount = ObjectAnimator.INFINITE
        pulseAnimation.interpolator = AccelerateDecelerateInterpolator()
        pulseAnimation.start()
    }

    private fun showAddScheduleDialog() {
        val calendar = Calendar.getInstance()
        val currentHour = calendar.get(Calendar.HOUR_OF_DAY)
        val currentMinute = calendar.get(Calendar.MINUTE)

        val timePickerDialog = TimePickerDialog(
            this,
            { _, selectedHour, selectedMinute ->
                addSchedule(selectedHour, selectedMinute)
            },
            currentHour,
            currentMinute,
            true
        )

        timePickerDialog.show()
    }

    private fun addSchedule(hour: Int, minute: Int) {
        val scheduleId = UUID.randomUUID().toString()
        val schedule = Schedule(
            id = scheduleId,
            hour = hour,
            minute = minute,
            enabled = true
        )

        database.child("schedules").child(scheduleId)
            .setValue(schedule)
            .addOnSuccessListener {
                val timeStr = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
                Toast.makeText(this, "Schedule added: $timeStr", Toast.LENGTH_SHORT).show()

                // Set alarm for this schedule
                setAlarmForSchedule(schedule)
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to add schedule", Toast.LENGTH_SHORT).show()
            }
    }

    private fun deleteSchedule(schedule: Schedule) {
        database.child("schedules").child(schedule.id)
            .removeValue()
            .addOnSuccessListener {
                Toast.makeText(this, "Schedule deleted", Toast.LENGTH_SHORT).show()

                // Cancel alarm for this schedule
                cancelAlarmForSchedule(schedule)
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to delete schedule", Toast.LENGTH_SHORT).show()
            }
    }

    private fun loadSchedules() {
        database.child("schedules").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                schedulesList.clear()
                for (scheduleSnapshot in snapshot.children) {
                    scheduleSnapshot.getValue(Schedule::class.java)?.let { schedule ->
                        schedulesList.add(schedule)
                    }
                }
                scheduleAdapter.notifyDataSetChanged()

                // Set alarms for all schedules
                setAlarmsForAllSchedules()
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@MainActivity, "Failed to load schedules", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun setAlarmsForAllSchedules() {
        schedulesList.forEach { schedule ->
            if (schedule.enabled) {
                setAlarmForSchedule(schedule)
            }
        }
    }

    private fun setAlarmForSchedule(schedule: Schedule) {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, schedule.hour)
            set(Calendar.MINUTE, schedule.minute)
            set(Calendar.SECOND, 0)

            // If the time has passed today, set for tomorrow
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, ScheduleReceiver::class.java).apply {
            putExtra("schedule_id", schedule.id)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            this,
            schedule.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Failed to set alarm", Toast.LENGTH_SHORT).show()
        }
    }

    private fun cancelAlarmForSchedule(schedule: Schedule) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, ScheduleReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            schedule.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(pendingIntent)
    }

    private fun startStatusCheck() {
        statusCheckRunnable = object : Runnable {
            override fun run() {
                // Check if we need to update UI
                updateMachineStatusUI()
                handler.postDelayed(this, 1000) // Update every second
            }
        }
        handler.post(statusCheckRunnable!!)
    }

    override fun onDestroy() {
        super.onDestroy()
        statusCheckRunnable?.let { handler.removeCallbacks(it) }
    }

    override fun onPause() {
        super.onPause()
        statusCheckRunnable?.let { handler.removeCallbacks(it) }
    }

    override fun onResume() {
        super.onResume()
        statusCheckRunnable?.let { handler.post(it) }
    }
}