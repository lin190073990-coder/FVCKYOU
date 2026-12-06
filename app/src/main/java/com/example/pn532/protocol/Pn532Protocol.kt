package com.example.pn532.protocol

import com.example.pn532.transport.Pn532Transport
import kotlinx.coroutines.delay

data class NfcTarget(
    val targetNumber: Int,
    val atqa: ByteArray,
    val sak: Byte,
    val uid: ByteArray
) {
    val uidHex: String get() = uid.joinToString("") { "%02X".format(it) }
}

/** 封装与 PN532 的完整命令-应答流程，上层只需调用这里的挂起函数 */
class Pn532Protocol(private val transport: Pn532Transport) {

    private var wokenUp = false

    private suspend fun ensureWakeup() {
        if (!wokenUp) {
            transport.write(Pn532Frame.WAKEUP)
            delay(10)
            wokenUp = true
        }
    }

    /** 发送一条命令并等待数据应答：先等 ACK，再等真正的响应帧 */
    private suspend fun sendCommand(commandCode: Byte, params: ByteArray = ByteArray(0)): ByteArray {
        ensureWakeup()
        transport.write(Pn532Frame.encode(commandCode, params))

        val ack = transport.read(500)
        require(ack.isNotEmpty() && Pn532Frame.isAck(ack)) {
            "未收到 ACK，命令: 0x%02X".format(commandCode)
        }

        val response = transport.read(1000)
        require(response.isNotEmpty()) { "命令超时，未收到响应: 0x%02X".format(commandCode) }
        return Pn532Frame.decode(response) // [responseCode, data...]
    }

    suspend fun getFirmwareVersion(): String {
        val data = sendCommand(Pn532Commands.GET_FIRMWARE_VERSION)
        // data[0]=0x03 响应码, data[1]=IC, data[2]=Ver, data[3]=Rev, data[4]=Support
        return "IC=0x%02X Ver=%d.%d".format(data[1], data[2].toInt(), data[3].toInt())
    }

    suspend fun samConfigurationNormalMode() {
        sendCommand(Pn532Commands.SAM_CONFIGURATION, Pn532Commands.samConfigurationNormalMode())
    }

    /** 寻卡一次；没找到返回 null。建议在协程循环中反复调用实现"轮询寻卡" */
    suspend fun inListPassiveTarget(): NfcTarget? {
        val data = sendCommand(
            Pn532Commands.IN_LIST_PASSIVE_TARGET,
            Pn532Commands.inListPassiveTarget106kbpsTypeA()
        )
        val nbTargets = data[1].toInt()
        if (nbTargets == 0) return null

        var idx = 2
        val targetNumber = data[idx++].toInt()
        val atqa = data.copyOfRange(idx, idx + 2); idx += 2
        val sak = data[idx++]
        val uidLength = data[idx++].toInt()
        val uid = data.copyOfRange(idx, idx + uidLength)
        return NfcTarget(targetNumber, atqa, sak, uid)
    }

    /** 向卡片透传命令（Mifare 认证/读/写、Ultralight 读/写等），返回卡片的原始响应数据 */
    suspend fun inDataExchange(targetNumber: Int, cardCommand: ByteArray): ByteArray {
        val data = sendCommand(
            Pn532Commands.IN_DATA_EXCHANGE,
            Pn532Commands.inDataExchange(targetNumber, cardCommand)
        )
        val status = data[1]
        require(status == 0x00.toByte()) { "InDataExchange 失败，status=0x%02X".format(status) }
        return data.copyOfRange(2, data.size)
    }

    suspend fun inRelease(targetNumber: Int = 1) {
        sendCommand(Pn532Commands.IN_RELEASE, Pn532Commands.inRelease(targetNumber))
    }

    // ---------- 便捷封装：Mifare Classic ----------

    /** 对指定块所在扇区做 Key A 认证 */
    suspend fun mifareAuth(
        target: NfcTarget,
        block: Int,
        key: ByteArray,
        keyType: Byte = MifareClassicCommands.AUTH_KEY_A
    ) {
        inDataExchange(target.targetNumber, MifareClassicCommands.auth(keyType, block, key, target.uid))
    }

    suspend fun mifareReadBlock(target: NfcTarget, block: Int): ByteArray =
        inDataExchange(target.targetNumber, MifareClassicCommands.readBlock(block))

    suspend fun mifareWriteBlock(target: NfcTarget, block: Int, data: ByteArray) {
        inDataExchange(target.targetNumber, MifareClassicCommands.writeBlock(block, data))
    }

    /** 用常见密钥字典尝试对某个块认证，成功返回命中的密钥，否则返回 null */
    suspend fun mifareTryCommonKeys(target: NfcTarget, block: Int): ByteArray? {
        for (key in MifareClassicCommands.COMMON_KEYS) {
            try {
                mifareAuth(target, block, key)
                return key
            } catch (_: IllegalArgumentException) {
                // 认证失败，继续尝试下一把密钥
            }
        }
        return null
    }

    // ---------- 便捷封装：NTAG / Ultralight ----------

    suspend fun ultralightReadPage(target: NfcTarget, page: Int): ByteArray =
        inDataExchange(target.targetNumber, UltralightCommands.readPage(page))

    suspend fun ultralightWritePage(target: NfcTarget, page: Int, data: ByteArray) {
        inDataExchange(target.targetNumber, UltralightCommands.writePage(page, data))
    }
}
