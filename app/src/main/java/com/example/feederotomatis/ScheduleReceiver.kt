package com.example.feederotomatis

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.firebase.database.FirebaseDatabase

class ScheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getStringExtra("schedule_id")

        if (scheduleId != null) {
            // Trigger machine ON
            val database = FirebaseDatabase.getInstance().reference
            val status = MachineStatus(
                on = true,
                lastUpdate = System.currentTimeMillis()
            )

            database.child("machine_status")
                .setValue(status)
                .addOnSuccessListener {
                    // Schedule executed successfully
                    // The machine will handle turning itself off
                }
                .addOnFailureListener {
                    // Failed to execute schedule
                }
        }
    }
}