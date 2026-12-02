package com.vedant.pocketspace

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

class SpaceAdminReceiver : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        super.onProfileProvisioningComplete(context, intent)

        val manager = context.getSystemService(DevicePolicyManager::class.java)
        val admin = ComponentName(context, SpaceAdminReceiver::class.java)

        try {
            if (manager.isProfileOwnerApp(context.packageName)) {
                manager.setProfileName(admin, "Pocket Space")
                manager.setOrganizationName(admin, "Pocket Space")
            }
        } catch (_: SecurityException) {
            // The Android provisioning UI remains in control if OEM policy blocks this.
        }
    }
}
