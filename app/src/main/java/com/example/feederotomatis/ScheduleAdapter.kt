package com.example.feederotomatis

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.*

class ScheduleAdapter(
    private val schedules: List<Schedule>,
    private val onDeleteClick: (Schedule) -> Unit
) : RecyclerView.Adapter<ScheduleAdapter.ScheduleViewHolder>() {

    class ScheduleViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val timeText: TextView = view.findViewById(R.id.timeText)
        val statusText: TextView = view.findViewById(R.id.statusText)
        val deleteButton: ImageButton = view.findViewById(R.id.deleteButton)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ScheduleViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_schedule, parent, false)
        return ScheduleViewHolder(view)
    }

    override fun onBindViewHolder(holder: ScheduleViewHolder, position: Int) {
        val schedule = schedules[position]

        // Format time
        val timeString = String.format(
            Locale.getDefault(),
            "%02d:%02d",
            schedule.hour,
            schedule.minute
        )

        holder.timeText.text = timeString
        holder.statusText.text = if (schedule.enabled) "ACTIVE" else "INACTIVE"

        // Set colors based on status
        if (schedule.enabled) {
            holder.statusText.setTextColor(
                holder.itemView.context.getColor(android.R.color.holo_green_light)
            )
        } else {
            holder.statusText.setTextColor(
                holder.itemView.context.getColor(android.R.color.darker_gray)
            )
        }

        holder.deleteButton.setOnClickListener {
            onDeleteClick(schedule)
        }
    }

    override fun getItemCount(): Int = schedules.size
}