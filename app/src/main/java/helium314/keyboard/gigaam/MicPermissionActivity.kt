// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.gigaam

import android.Manifest
import android.app.Activity
import android.os.Bundle

/** A keyboard cannot show the permission dialog itself; this invisible screen does it and closes. */
class MicPermissionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 0)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        finish()
    }
}
