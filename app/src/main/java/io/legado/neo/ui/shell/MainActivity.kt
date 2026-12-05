package io.legado.neo.ui.shell

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import io.legado.neo.R
import io.legado.neo.ui.PlaceholderFragment
import io.legado.neo.ui.discover.DiscoverFragment
import io.legado.neo.ui.me.MeFragment
import io.legado.neo.ui.shelf.ShelfFragment
import io.legado.neo.ui.subs.SubsFragment

/**
 * 全局壳：四个一级 Tab（书架 / 发现 / 订阅 / 我的）。
 * 采用 add + show/hide 而非 replace，保留各 Tab 的滚动位置与输入态。
 */
class MainActivity : AppCompatActivity() {

    private lateinit var nav: BottomNavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        nav = findViewById(R.id.nav)

        nav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.tab_shelf -> switchTo(TAG_SHELF)
                R.id.tab_discover -> switchTo(TAG_DISCOVER)
                R.id.tab_subs -> switchTo(TAG_SUBS)
                R.id.tab_me -> switchTo(TAG_ME)
                else -> return@setOnItemSelectedListener false
            }
            true
        }

        nav.setOnItemReselectedListener { item ->
            if (item.itemId == R.id.tab_shelf) {
                (supportFragmentManager.findFragmentByTag(TAG_SHELF) as? ShelfFragment)?.scrollToTop()
            }
        }

        if (savedInstanceState == null) {
            nav.selectedItemId = R.id.tab_shelf
        }
    }

    private fun switchTo(tag: String) {
        val fm = supportFragmentManager
        val tx = fm.beginTransaction()

        val existing = fm.findFragmentByTag(tag)
        val target: Fragment
        if (existing == null) {
            target = createFragment(tag)
            tx.add(R.id.container, target, tag)
        } else {
            target = existing
        }

        for (fragment in fm.fragments) {
            if (fragment !== target && !fragment.isHidden) {
                tx.hide(fragment)
            }
        }
        if (target.isAdded && target.isHidden) {
            tx.show(target)
        }
        tx.commitNow()
    }

    private fun createFragment(tag: String): Fragment = when (tag) {
        TAG_SHELF -> ShelfFragment()
        TAG_DISCOVER -> DiscoverFragment()
        TAG_SUBS -> SubsFragment()
        TAG_ME -> MeFragment()
        else -> PlaceholderFragment.newInstance(tag)
    }

    companion object {
        private const val TAG_SHELF = "shelf"
        private const val TAG_DISCOVER = "discover"
        private const val TAG_SUBS = "subs"
        private const val TAG_ME = "me"
    }
}
