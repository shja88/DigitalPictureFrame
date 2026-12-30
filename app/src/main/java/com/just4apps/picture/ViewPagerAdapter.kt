package com.just4apps.picture

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.viewpager.widget.PagerAdapter
import androidx.viewpager.widget.ViewPager
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target

class ViewPagerAdapter(
    private val context: Context,
    private val imageList: List<String>,
    private val onPageShown: () -> Unit
) : PagerAdapter() {

    // the page that is shown now, null until it's created
    var currentPage: View? = null
        private set

    override fun setPrimaryItem(container: ViewGroup, position: Int, `object`: Any) {
        // called often, also when nothing changed
        if (currentPage !== `object`) {
            currentPage = `object` as View
            onPageShown()
        }
    }

    override fun isViewFromObject(view: View, `object`: Any): Boolean {
        return view == `object`
    }

    override fun getCount(): Int {
        return imageList.size
    }

    override fun instantiateItem(container: ViewGroup, position: Int): Any {
        val inflater = LayoutInflater.from(context)
        val view = inflater.inflate(R.layout.pager_item, container, false)

        val imageView = view.findViewById<ImageView>(R.id.imageView)
        val isVideo = isVideo(imageList[position])
        val description = if (isVideo) R.string.video_position else R.string.photo_position
        view.contentDescription = context.getString(description, position + 1, imageList.size)
        val errorMessage = view.findViewById<TextView>(R.id.errorMessage)
        errorMessage.setText(if (isVideo) R.string.video_unplayable else R.string.photo_unreadable)
        // for a video, its first frame is shown until it plays
        Glide.with(context).load(imageList[position]).frame(0)
            // the video player shows the message of a video
            .listener(if (isVideo) null else ErrorMessageUpdater(errorMessage))
            .into(imageView)

        container.addView(view)

        return view
    }

    override fun destroyItem(container: ViewGroup, position: Int, `object`: Any) {
        val viewPager = container as ViewPager
        val view = `object` as View
        viewPager.removeView(view)
    }

    // without a message, a photo that can't be read would be a black slide
    private class ErrorMessageUpdater(private val errorMessage: View) : RequestListener<Drawable> {
        override fun onLoadFailed(
            e: GlideException?, model: Any?, target: Target<Drawable>, isFirstResource: Boolean
        ): Boolean {
            errorMessage.isVisible = true
            return false
        }

        override fun onResourceReady(
            resource: Drawable, model: Any, target: Target<Drawable>?, dataSource: DataSource, isFirstResource: Boolean
        ): Boolean {
            errorMessage.isVisible = false
            return false
        }
    }
}

