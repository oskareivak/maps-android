package ee.oseiva.gmapapp.utility

import android.content.Context

object User {

    fun isLoggedIn(context: Context): Boolean {
        val sharedPreferences = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val value = (sharedPreferences.getString("_jwt", null) != null && sharedPreferences.getString("_jwt", null) != null)
        return value
    }
}