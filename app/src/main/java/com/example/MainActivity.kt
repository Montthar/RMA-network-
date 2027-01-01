package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.RMA_LOCAL_OPERATOR_UID
import com.example.security.configureAppCheck
import com.example.ui.RmaMainApp
import com.example.ui.theme.RmaTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase operations.
        configureAppCheck(this, intent)
        val firebaseConfigured = FirebaseApp.getApps(this).isNotEmpty()
        enableEdgeToEdge()

        val startTabKey = intent?.getStringExtra("rma_start_tab")

        setContent {
            RmaTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    var currentUser by remember(firebaseConfigured) {
                        mutableStateOf(if (firebaseConfigured) Firebase.auth.currentUser else null)
                    }
                    DisposableEffect(firebaseConfigured) {
                        if (!firebaseConfigured) {
                            onDispose {}
                        } else {
                            val listener = FirebaseAuth.AuthStateListener { auth ->
                                currentUser = auth.currentUser
                            }
                            Firebase.auth.addAuthStateListener(listener)
                            onDispose { Firebase.auth.removeAuthStateListener(listener) }
                        }
                    }

                    val user = currentUser
                    val isLocalMode = (user == null)
                    val activeUid = user?.uid ?: RMA_LOCAL_OPERATOR_UID
                    val activeName = user?.displayName
                        ?: user?.email?.substringBefore("@")
                        ?: "مالك RMA"

                    key(activeUid) {
                        RmaMainApp(
                            currentUserId = activeUid,
                            displayName = activeName,
                            isLocalMode = isLocalMode,
                            startTabKey = startTabKey
                        )
                    }
                }
            }
        }
    }
}
