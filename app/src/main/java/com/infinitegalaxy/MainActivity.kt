package com.infinitegalaxy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val GalaxyBackground = Color(0xFF090812)
private val GalaxyPurple = Color(0xFF9B75FF)
private val GalaxyBlue = Color(0xFF527CFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            InfiniteGalaxyApp()
        }
    }
}

@Composable
fun InfiniteGalaxyApp() {
    var selectedTab by remember { mutableIntStateOf(0) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = GalaxyPurple,
            secondary = GalaxyBlue,
            background = GalaxyBackground,
            surface = Color(0xFF171426)
        )
    ) {
        Scaffold(
            containerColor = GalaxyBackground,
            bottomBar = {
                NavigationBar(
                    containerColor = Color(0xFF141120)
                ) {
                    val tabs = listOf(
                        "Home",
                        "Games",
                        "Favorites",
                        "Settings"
                    )

                    tabs.forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = {
                                Text(
                                    when (index) {
                                        0 -> "✧"
                                        1 -> "▣"
                                        2 -> "★"
                                        else -> "⚙"
                                    }
                                )
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(GalaxyBackground)
                    .padding(padding)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(35.dp))

                Text(
                    text = "✧",
                    color = GalaxyPurple,
                    fontSize = 65.sp
                )

                Text(
                    text = "INFINITE GALAXY",
                    color = Color.White,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "EXPLORE. PLAY. CUSTOMIZE.",
                    color = GalaxyBlue,
                    fontSize = 11.sp,
                    letterSpacing = 3.sp
                )

                Spacer(modifier = Modifier.height(35.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF171426),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = when (selectedTab) {
                                0 -> "Welcome to Infinite Galaxy"
                                1 -> "Your game library"
                                2 -> "Your favorites"
                                else -> "Application settings"
                            },
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Your universe of Nintendo DS gaming begins here.",
                            color = Color.LightGray,
                            fontSize = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(25.dp))

                Text(
                    text = "INFINITE GALAXY v0.1.0",
                    color = Color.Gray,
                    fontSize = 11.sp
                )
            }
        }
    }
}
