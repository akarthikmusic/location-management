package com.example.userlocation

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.userlocation.databinding.ItemLocationBinding
import java.text.SimpleDateFormat
import java.util.*

class LocationAdapter(
    private val on_item_click: (LocationData) -> Unit
) : ListAdapter<LocationData, LocationAdapter.LocationViewHolder>(DiffCallback) {

    class LocationViewHolder(private val binding: ItemLocationBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(location: LocationData, on_click: (LocationData) -> Unit) {
            binding.location.text = "Latitude: ${String.format("%.6f", location.latitude)}, " +
                    "Longtitude: ${String.format("%.6f", location.longitude)}"

            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            binding.time.text = sdf.format(Date(location.timestamp))

            binding.root.setOnClickListener { on_click(location) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, view_type: Int): LocationViewHolder {
        val binding = ItemLocationBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return LocationViewHolder(binding)
    }

    override fun onBindViewHolder(holder: LocationViewHolder, position: Int) {
        holder.bind(getItem(position), on_item_click)
    }

    companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<LocationData>() {
            override fun areItemsTheSame(old_item: LocationData, new_item: LocationData): Boolean {
                return old_item.id == new_item.id
            }

            override fun areContentsTheSame(old_item: LocationData, new_item: LocationData): Boolean {
                return old_item == new_item
            }
        }
    }
}