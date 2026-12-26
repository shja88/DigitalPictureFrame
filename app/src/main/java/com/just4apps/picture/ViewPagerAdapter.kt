package com.just4apps.picture

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.viewpager.widget.PagerAdapter
import androidx.viewpager.widget.ViewPager
import com.bumptech.glide.Glide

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
        val description = if (isVideo(imageList[position])) R.string.video_position else R.string.photo_position
        view.contentDescription = context.getString(description, position + 1, imageList.size)
        // for a video, its first frame is shown until it plays
        Glide.with(context).load(imageList[position]).frame(0).into(imageView)

        container.addView(view)

        return view
    }

    override fun destroyItem(container: ViewGroup, position: Int, `object`: Any) {
        val viewPager = container as ViewPager
        val view = `object` as View
        viewPager.removeView(view)
    }
}

