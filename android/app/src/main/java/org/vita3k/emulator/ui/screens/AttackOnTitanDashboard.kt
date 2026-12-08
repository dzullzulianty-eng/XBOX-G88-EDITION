package org.vita3k.emulator.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.vita3k.emulator.data.AppInfo
import org.vita3k.emulator.data.FirmwareInstallState

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun AttackOnTitanDashboard(
    initialized: Boolean,
    loading: Boolean,
    app: AppInfo?,
    firmwareInstallState: FirmwareInstallState,
    onLaunch: (AppInfo) -> Unit,
    onImportGameZip: () -> Unit
) {
    val background = Color(0xFF0B1117)
    val surface = Color(0xFF17212A)
    val primaryText = Color(0xFFF1F3F4)
    val secondaryText = Color(0xFFB7C0C7)
    val accent = Color(0xFFB65A43)
    val hasFirmware = firmwareInstallState.hasRequiredComponents
    val gameIsInstalled = app != null

    Scaffold(
        containerColor = background,
        topBar = {
            // After a successful import, the launch screen intentionally contains
            // only the PLAY GAME action. Keep the app title on the import screen.
            if (!gameIsInstalled) {
                TopAppBar(
                    title = {
                        Text(
                            text = "ATTACK ON TITAN",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = background,
                        titleContentColor = primaryText
                    )
                )
            }
        }
    ) { contentPadding ->
        if (gameIsInstalled) {
            // Minimal post-import dashboard: no guide, game metadata, re-import
            // action, firmware panel, or other secondary content.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = { app?.let(onLaunch) },
                    enabled = hasFirmware,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("PLAY GAME", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = surface
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when {
                            loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        "Sedang memeriksa game…",
                                        color = primaryText,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            !initialized -> {
                                Text(
                                    "Emulator belum siap. Tutup dan buka kembali aplikasi, lalu coba lagi.",
                                    color = secondaryText,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            else -> {
                                Text(
                                    "IMPORT GAME",
                                    color = primaryText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Pilih satu file ZIP berisi dump game Attack on Titan PS Vita milik Anda yang sudah didekripsi.",
                                    color = secondaryText,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Button(
                                    onClick = onImportGameZip,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        "IMPORT ATTACK ON TITAN ZIP",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = surface
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "CARA MENYIAPKAN FILE GAME",
                            color = primaryText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "1. Siapkan dump Attack on Titan PS Vita milik Anda sendiri dalam format NoNpDrm yang sudah didekripsi.",
                            color = secondaryText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "2. Buka arsip game menggunakan ZArchiver, lalu pilih Ekstrak. Tunggu sampai proses ekstrak selesai.",
                            color = secondaryText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "3. Gunakan folder dump NoNpDrm Attack on Titan hasil ekstrak. Jangan mencampurnya dengan folder update atau DLC.",
                            color = secondaryText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "4. Di ZArchiver, pilih folder game hasil ekstrak, lalu kompres menjadi satu file ZIP. Pastikan folder sce_sys dan file sce_sys/param.sfo tetap berada di dalam ZIP.",
                            color = secondaryText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "5. Tunggu sampai proses kompres selesai sepenuhnya.",
                            color = secondaryText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "6. Kembali ke aplikasi, tekan IMPORT ATTACK ON TITAN ZIP, lalu pilih file ZIP yang baru dibuat.",
                            color = secondaryText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Aplikasi akan memeriksa param.sfo dan Title ID wilayah game sebelum memulai pemasangan. Gunakan hanya dump milik sendiri yang diperoleh secara sah.",
                            color = Color(0xFF929EA7),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
