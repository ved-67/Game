package com.vedant.pocketspace

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class SpaceApp(
    val title: String,
    val packageName: String,
    val launcherInfo: LauncherActivityInfo,
    val profile: UserHandle
)

private data class SpaceState(
    val profile: UserHandle? = null,
    val apps: List<SpaceApp> = emptyList(),
    val paused: Boolean = false,
    val message: String = "A separate app space, managed by Android."
)

class MainActivity : ComponentActivity() {
    private var spaceState by mutableStateOf(SpaceState())
    private lateinit var provisioningLauncher: ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = AndroidColor.rgb(8, 12, 22)
        window.navigationBarColor = AndroidColor.rgb(8, 12, 22)

        if (handleProvisioningIntent()) return

        provisioningLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) {
            refreshSpace()
        }

        refreshSpace()

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF8AA7FF),
                    onPrimary = Color(0xFF071126),
                    secondary = Color(0xFF8BE0D3),
                    background = Color(0xFF080C16),
                    surface = Color(0xFF111827),
                    surfaceVariant = Color(0xFF1B2638),
                    onSurface = Color(0xFFE9EEF8),
                    onSurfaceVariant = Color(0xFFB2BED0)
                )
            ) {
                PocketSpaceScreen(
                    state = spaceState,
                    onSetup = ::startProfileSetup,
                    onAddApps = ::openWorkPlayStore,
                    onRefresh = ::refreshSpace,
                    onLaunch = ::launchWorkApp
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSpace()
    }

    private fun handleProvisioningIntent(): Boolean {
        when (intent?.action) {
            DevicePolicyManager.ACTION_GET_PROVISIONING_MODE -> {
                val response = Intent().putExtra(
                    DevicePolicyManager.EXTRA_PROVISIONING_MODE,
                    DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE
                )
                setResult(Activity.RESULT_OK, response)
                finish()
                return true
            }

            DevicePolicyManager.ACTION_ADMIN_POLICY_COMPLIANCE -> {
                val manager = getSystemService(DevicePolicyManager::class.java)
                val admin = ComponentName(this, SpaceAdminReceiver::class.java)
                try {
                    if (manager.isProfileOwnerApp(packageName)) {
                        manager.setProfileName(admin, "Pocket Space")
                        manager.setOrganizationName(admin, "Pocket Space")
                    }
                } catch (_: SecurityException) {
                    // Keep provisioning user-driven if profile policy is restricted.
                }
                setResult(Activity.RESULT_OK)
                finish()
                return true
            }
        }
        return false
    }

    private fun startProfileSetup() {
        val manager = getSystemService(DevicePolicyManager::class.java)
        val action = DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE

        if (!manager.isProvisioningAllowed(action)) {
            spaceState = spaceState.copy(
                message = "Android is not allowing a new work profile right now. Check Settings for an existing work profile or device-management restriction."
            )
            return
        }

        val setupIntent = Intent(action).putExtra(
            DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
            ComponentName(this, SpaceAdminReceiver::class.java)
        )

        try {
            provisioningLauncher.launch(setupIntent)
        } catch (error: Exception) {
            spaceState = spaceState.copy(
                message = "This phone did not start Android's profile setup flow. The device manufacturer may have disabled managed profiles."
            )
        }
    }

    private fun refreshSpace() {
        try {
            val launcherApps = getSystemService(LauncherApps::class.java)
            val currentUser = Process.myUserHandle()
            val workUser = launcherApps.profiles.firstOrNull { it != currentUser }

            if (workUser == null) {
                spaceState = SpaceState(
                    message = "No Pocket Space profile is set up yet. Create one with Android's built-in Work Profile setup."
                )
                return
            }

            val userManager = getSystemService(UserManager::class.java)
            val paused = userManager.isQuietModeEnabled(workUser)

            val apps = launcherApps.getActivityList(null, workUser)
                .filterNot {
                    val packageName = it.applicationInfo.packageName
                    packageName == this.packageName || packageName == "com.android.vending"
                }
                .distinctBy { it.applicationInfo.packageName }
                .sortedBy { it.label.toString().lowercase() }
                .map {
                    SpaceApp(
                        title = it.label?.toString()?.ifBlank { it.applicationInfo.packageName }
                            ?: it.applicationInfo.packageName,
                        packageName = it.applicationInfo.packageName,
                        launcherInfo = it,
                        profile = workUser
                    )
                }

            spaceState = SpaceState(
                profile = workUser,
                apps = apps,
                paused = paused,
                message = if (paused) {
                    "Your work profile is paused. Resume it from Android's Work Profile controls."
                } else {
                    "Your apps are stored in a separate Android profile."
                }
            )
        } catch (_: SecurityException) {
            spaceState = SpaceState(
                message = "Android did not allow this app to list work-profile apps. You can still manage the profile from system Settings."
            )
        } catch (_: Exception) {
            spaceState = SpaceState(
                message = "Could not read the work profile on this device. Try Refresh or use Android Settings."
            )
        }
    }

    private fun openWorkPlayStore() {
        val profile = spaceState.profile
        if (profile == null) {
            Toast.makeText(this, "Set up Pocket Space first.", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val store = getSystemService(LauncherApps::class.java)
                .getActivityList("com.android.vending", profile)
                .firstOrNull()

            if (store == null) {
                Toast.makeText(
                    this,
                    "Play Store is not available in this work profile. Open the Work tab in your launcher to check available apps.",
                    Toast.LENGTH_LONG
                ).show()
                return
            }

            getSystemService(LauncherApps::class.java).startMainActivity(
                store.componentName,
                profile,
                null,
                null
            )
        } catch (_: Exception) {
            Toast.makeText(this, "Could not open the work-profile Play Store.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchWorkApp(app: SpaceApp) {
        try {
            getSystemService(LauncherApps::class.java).startMainActivity(
                app.launcherInfo.componentName,
                app.profile,
                null,
                null
            )
        } catch (_: Exception) {
            Toast.makeText(this, "Android could not launch this work-profile app.", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun PocketSpaceScreen(
    state: SpaceState,
    onSetup: () -> Unit,
    onAddApps: () -> Unit,
    onRefresh: () -> Unit,
    onLaunch: (SpaceApp) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF080C16)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "POCKET SPACE",
                    color = Color(0xFF91AAFF),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "A second app space.",
                    color = Color(0xFFF2F5FC),
                    fontSize = 29.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Keep work-profile apps and their data separate from your personal profile.",
                    color = Color(0xFFABB8CC),
                    fontSize = 14.sp
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF121D31))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SPACE STATUS", color = Color(0xFF9EACC2), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Text(
                            text = if (state.profile == null) "NOT SET UP" else if (state.paused) "PAUSED" else "READY",
                            color = if (state.profile == null) Color(0xFFFFC978) else Color(0xFF8BE0D3),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (state.profile == null) "Create your separate space" else "Your second profile is connected",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = state.message,
                        color = Color(0xFFB7C4D8),
                        fontSize = 13.sp
                    )
                    if (state.profile == null) {
                        Button(
                            onClick = onSetup,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8AA7FF)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Set up Pocket Space", color = Color(0xFF071126), fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onAddApps,
                                modifier = Modifier.weight(1f),
                                enabled = !state.paused,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8AA7FF)),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Add apps", color = Color(0xFF071126), fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onRefresh,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Refresh")
                            }
                        }
                    }
                }
            }

            if (state.profile == null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF111827))
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("How it works", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(
                            text = "Android creates a separate Work Profile. Apps you install there keep their own data and accounts, separate from the personal profile. Setup is confirmed by Android; this app cannot silently create a profile.",
                            color = Color(0xFFB7C4D8),
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                Text(
                    text = "YOUR SPACE APPS  ·  " + state.apps.size,
                    color = Color(0xFF9EACC2),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
                if (state.apps.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("Your space is empty", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Tap Add apps to open Play Store in the Work Profile, then install the apps you want there.",
                                color = Color(0xFFB7C4D8),
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    state.apps.forEach { app ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
                            shape = RoundedCornerShape(16.dp),
                            onClick = { onLaunch(app) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(app.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text(app.packageName, color = Color(0xFF9EACC2), fontSize = 11.sp)
                                }
                                Text("OPEN  ›", color = Color(0xFF91AAFF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Text(
                    text = "Apps in Pocket Space are installed in Android's Work Profile, not copied into your personal profile. Your launcher may still show separate work-badged icons in its Work section.",
                    color = Color(0xFF8493AA),
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Android-managed separation • No device spoofing • No security-check bypasses",
                color = Color(0xFF64748B),
                fontSize = 10.sp
            )
        }
    }
}
