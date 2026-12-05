package com.example.pn532

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pn532.databinding.ActivityMainBinding
import com.example.pn532.protocol.NfcTarget
import com.example.pn532.protocol.Pn532Protocol
import com.example.pn532.transport.UsbSerialPn532Transport
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var transport: UsbSerialPn532Transport
    private lateinit var pn532: Pn532Protocol

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        transport = UsbSerialPn532Transport(this, logger = ::log)
        pn532 = Pn532Protocol(transport)

        binding.btnConnect.setOnClickListener { connect() }
        binding.btnScan.setOnClickListener { scanOnce() }
    }

    private fun log(msg: String) {
        runOnUiThread { binding.tvLog.append("$msg\n") }
    }

    private fun connect() {
        lifecycleScope.launch {
            log("正在连接 USB 设备…")
            val ok = runCatching { transport.connect() }
                .onFailure { log("连接失败: ${it.message}") }
                .getOrDefault(false)

            if (!ok) {
                log("未找到设备或未授权，请检查 OTG 线和权限弹窗")
                return@launch
            }

            log("USB 已连接，正在读取固件版本…")
            runCatching {
                val version = pn532.getFirmwareVersion()
                pn532.samConfigurationNormalMode()
                binding.tvFirmware.text = getString(R.string.firmware_format, version)
                log("初始化完成: $version")
            }.onFailure {
                log("初始化失败: ${it.message}")
            }
        }
    }

    private fun scanOnce() {
        lifecycleScope.launch {
            log("寻卡中…")
            runCatching { pn532.inListPassiveTarget() }
                .onSuccess { target: NfcTarget? ->
                    if (target == null) {
                        log("未发现卡片")
                    } else {
                        binding.tvCard.text = getString(
                            R.string.card_format,
                            target.uidHex,
                            String.format("0x%02X", target.sak)
                        )
                        log("发现卡片 UID=${target.uidHex}")
                        lifecycleScope.launch { runCatching { pn532.inRelease(target.targetNumber) } }
                    }
                }
                .onFailure { log("寻卡失败: ${it.message}") }
        }
    }

    override fun onDestroy() {
        transport.disconnect()
        super.onDestroy()
    }
}
