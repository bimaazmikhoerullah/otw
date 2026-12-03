package com.example.otwin.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.otwin.R
import com.example.otwin.databinding.ItemCityOptionBinding
import com.example.otwin.databinding.ItemGalleryImageBinding
import com.example.otwin.databinding.ItemNotificationBinding
import com.example.otwin.model.AppNotification
import com.example.otwin.model.FormatUtils

class GalleryImageAdapter(
    private val imageUrls: List<String>
) : RecyclerView.Adapter<GalleryImageAdapter.GalleryViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GalleryViewHolder {
        val binding = ItemGalleryImageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return GalleryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: GalleryViewHolder, position: Int) {
        val url = imageUrls.getOrNull(position).orEmpty()
        if (url.isNotBlank()) {
            holder.binding.ivGallerySlide.load(url) {
                crossfade(true)
                placeholder(R.drawable.bg_card_secondary)
                error(R.drawable.bg_card_secondary)
            }
        } else {
            holder.binding.ivGallerySlide.setImageResource(R.drawable.bg_card_secondary)
        }
    }

    override fun getItemCount(): Int = imageUrls.size.coerceAtLeast(1)

    class GalleryViewHolder(val binding: ItemGalleryImageBinding) :
        RecyclerView.ViewHolder(binding.root)
}

class CityOptionAdapter(
    private val cities: List<String>,
    private val selectedCity: String,
    private val onSelect: (String) -> Unit
) : RecyclerView.Adapter<CityOptionAdapter.CityViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CityViewHolder {
        val binding = ItemCityOptionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CityViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CityViewHolder, position: Int) {
        val city = cities[position]
        holder.binding.tvCityName.text = city
        val isActive = city.equals(selectedCity, ignoreCase = true)
        holder.binding.tvCitySelectedTag.visibility = if (isActive) View.VISIBLE else View.GONE
        holder.binding.root.setOnClickListener { onSelect(city) }
    }

    override fun getItemCount(): Int = cities.size

    class CityViewHolder(val binding: ItemCityOptionBinding) :
        RecyclerView.ViewHolder(binding.root)
}

class NotificationAdapter(
    private val items: List<AppNotification>,
    private val onClick: (AppNotification) -> Unit
) : RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NotificationViewHolder {
        val binding = ItemNotificationBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return NotificationViewHolder(binding)
    }

    override fun onBindViewHolder(holder: NotificationViewHolder, position: Int) {
        val item = items[position]
        holder.binding.tvNotificationTitle.text = item.title
        holder.binding.tvNotificationBody.text = item.message
        holder.binding.tvNotificationTime.text = FormatUtils.formatTimestampIndo(item.createdAtMillis)
        holder.binding.root.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = items.size

    class NotificationViewHolder(val binding: ItemNotificationBinding) :
        RecyclerView.ViewHolder(binding.root)
}
