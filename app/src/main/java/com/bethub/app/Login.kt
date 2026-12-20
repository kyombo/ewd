package com.bethub.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LoginScreen(store: Store) {
    var creating by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf(store.lastUser) }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val t = rememberInfiniteTransition(label = "drift")
    val drift by t.animateFloat(
        initialValue = -110f, targetValue = 110f, label = "d",
        animationSpec = infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing), RepeatMode.Reverse)
    )

    GradientBox(Modifier.fillMaxSize()) {
        Box(
            Modifier.offset(x = drift.dp, y = (-230).dp).size(300.dp)
                .clip(CircleShape).background(Emerald.copy(alpha = 0.30f)).blur(60.dp)
        )
        Box(
            Modifier.align(Alignment.BottomEnd).offset(x = (-drift).dp, y = 60.dp).size(260.dp)
                .clip(CircleShape).background(Gold.copy(alpha = 0.22f)).blur(60.dp)
        )

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().imePadding()
                .padding(horizontal = 22.dp).padding(top = 40.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Box(
                Modifier.size(92.dp).clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(Emerald, Teal))),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Star, null, tint = Color.White, modifier = Modifier.size(44.dp)) }

            Text("BetHub", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "All your betting sites.\nOne smart, safe place.",
                color = Color.White.copy(alpha = 0.75f), fontSize = 17.sp, textAlign = TextAlign.Center
            )

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(28.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().clip(CircleShape).background(Color.White.copy(alpha = 0.08f)).padding(4.dp)
                ) {
                    AuthTab("Sign in", !creating, Modifier.weight(1f)) { creating = false; error = null }
                    AuthTab("Create account", creating, Modifier.weight(1f)) { creating = true; error = null }
                }

                AuthField(username, { username = it }, "Username", Icons.Filled.Person)
                AuthField(
                    password, { password = it }, "Password", Icons.Filled.Lock,
                    secret = !showPw, keyboard = KeyboardType.Password,
                    trailing = {
                        TextButton(onClick = { showPw = !showPw }) {
                            Text(if (showPw) "Hide" else "Show", color = Emerald)
                        }
                    }
                )
                if (creating) {
                    AuthField(confirm, { confirm = it }, "Repeat password", Icons.Filled.Check,
                        secret = true, keyboard = KeyboardType.Password)
                }

                error?.let { Text(it, color = Color(0xFFFF8C8C), fontSize = 13.sp) }

                PrimaryButton(
                    text = if (creating) "Create my account" else "Sign in",
                    onClick = {
                        error = if (creating) {
                            if (password != confirm) "The two passwords do not match."
                            else store.register(username, password)
                        } else store.login(username, password)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    if (creating) "Your data stays on this phone. Every account has its own private data."
                    else "Welcome back. Your sites, bets and limits are waiting.",
                    color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(
                "18+ only. Bet only what you can afford to lose.\nBetHub never places bets for you.",
                color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp, textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun AuthTab(title: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(CircleShape)
            .background(if (active) Brush.horizontalGradient(listOf(Emerald, Teal)) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
            .clickableNoRipple(onClick).padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(title, color = if (active) Color.White else Color.White.copy(alpha = 0.6f), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AuthField(
    value: String, onValue: (String) -> Unit, label: String, icon: ImageVector,
    secret: Boolean = false, keyboard: KeyboardType = KeyboardType.Text,
    trailing: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value, onValueChange = onValue, singleLine = true,
        placeholder = { Text(label, color = Color.White.copy(alpha = 0.45f)) },
        leadingIcon = { Icon(icon, null, tint = Emerald) },
        trailingIcon = trailing,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.08f), unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
            focusedBorderColor = Emerald, unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
            cursorColor = Emerald
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
