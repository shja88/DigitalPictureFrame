package com.just4apps.picture.shared

import android.net.Uri
import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.just4apps.picture.R
import com.just4apps.picture.isVideo

// a photo or a video
data class ImageItem(val uri: Uri, var isSelected: Boolean = false, val videoDurationMs: Long = 0)

class SelectableImageRecyclerViewAdapter(
    private val items: List<ImageItem>,
    private val clickCallback: (Int) -> Unit
) : RecyclerView.Adapter<SelectableImageRecyclerViewAdapter.VH>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_image, parent, false)
        return VH(view, clickCallback)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(items[position])
        val description = if (isVideo(items[position].uri.toString())) R.string.video_position else R.string.photo_position
        holder.itemView.contentDescription =
            holder.itemView.context.getString(description, position + 1, items.size)
    }

    class VH(itemView: View, val clickCb: (Int)->Unit) : RecyclerView.ViewHolder(itemView) {
        private val imgThumb: ImageView = itemView.findViewById(R.id.imgThumb)
        private val overlay: View = itemView.findViewById(R.id.overlay)
        private val checkIcon: ImageView = itemView.findViewById(R.id.checkIcon)

        private val videoBadge: TextView = itemView.findViewById(R.id.videoBadge)

        fun bind(model: ImageItem) {
            // load thumbnail
            Glide.with(itemView)
                .load(model.uri)
                .fitCenter()
                .into(imgThumb)

            videoBadge.isVisible = isVideo(model.uri.toString())
            // a very short or unreadable video has no duration
            videoBadge.text = model.videoDurationMs.takeIf { it > 0 }
                ?.let { DateUtils.formatElapsedTime((it / 1000).coerceAtLeast(1)) }
            videoBadge.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.play, 0, 0, 0)

            // update selection UI
            val vis = if (model.isSelected) View.VISIBLE else View.GONE
            overlay.visibility  = vis
            checkIcon.visibility = vis

            // screen readers announce the image as a checkbox
            ViewCompat.setAccessibilityDelegate(itemView, object : AccessibilityDelegateCompat() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = CheckBox::class.java.name
                    info.isCheckable = true
                    info.isChecked = model.isSelected
                }
            })

            itemView.setOnClickListener {
                // use bindingAdapterPosition instead of adapterPosition
                val pos = bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) {
                    clickCb(pos)
                }
            }
        }
    }
}
