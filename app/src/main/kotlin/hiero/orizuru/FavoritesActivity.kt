package hiero.orizuru

import android.content.Intent
import android.os.Bundle

/** Whether the home screen has a few apps on it, when, and which. */
class FavoritesActivity : Page() {
    private val apps by lazy { Apps(this) }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Screens.see(this)
    }

    override fun onResume() {
        super.onResume()
        show()
    }

    /** The home screen then shows the result once, as after unlocking. */
    override fun onPause() {
        Unlock.waiting = true
        super.onPause()
    }

    private fun choose() = startActivity(Intent(this, PickerActivity::class.java).putExtra("favorites", true))

    private fun show() {
        val now = apps.favorites
        page.removeAllViews()
        header(getString(R.string.favorites))
        group(getString(R.string.favorites_when)).apply {
            choice(this, Favorites.Show.entries.map { it to getString(it.label) }, now.show) {
                apps.favorites = now.copy(show = it)
                show()
                if (it != Favorites.Show.NEVER && now.keys.isEmpty()) choose()
            }
            note(this, getString(when (now.show) {
                Favorites.Show.NEVER -> R.string.favorites_never_more
                Favorites.Show.UNLOCK -> R.string.favorites_unlock_more
                Favorites.Show.ALWAYS -> R.string.favorites_always_more
            }))
        }
        if (now.show != Favorites.Show.NEVER) group(getString(R.string.apps_group)).apply {
            row(this, R.drawable.ic_star, getString(R.string.choose_apps), count(R.plurals.apps_chosen, now.keys.size)) { choose() }
            note(this, getString(R.string.favorites_hold))
        }
    }
}
