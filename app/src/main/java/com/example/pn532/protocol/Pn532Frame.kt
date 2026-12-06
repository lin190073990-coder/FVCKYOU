package com.example.pn532.protocol

/**
 * PN532 数据帧编解码
 * 帧格式（Host -> PN532）：
 *   00 00 FF LEN LCS TFI PD0...PDn DCS 00
 * TFI: 0xD4 = Host->PN532, 0xD5 = PN532->Host
 * 详见 PN532 数据手册 UM0701-02 第 6 章
 */
object Pn532Frame {

    private const val PREAMBLE: Byte = 0x00
    private const val START_CODE_1: Byte = 0x00
    private const val START_CODE_2: Byte = 0xFF.toByte()
    private const val POSTAMBLE: Byte = 0x00
    const val TFI_HOST_TO_PN532: Byte = 0xD4.toByte()
    const val TFI_PN532_TO_HOST: Byte = 0xD5.toByte()

    val ACK_FRAME = byteArrayOf(0x00, 0x00, 0xFF.toByte(), 0x00, 0xFF.toByte(), 0x00)
    val NACK_FRAME = byteArrayOf(0x00, 0x00, 0xFF.toByte(), 0xFF.toByte(), 0x00, 0x00)

    /** 唤醒 HSU（串口模式）用的前导字节，首次通信前发送一次即可 */
    val WAKEUP = byteArrayOf(0x55, 0x55, 0, 0, 0, 0, 0, 0, 0, 0)

    /**
     * 构造一帧 Host->PN532 的普通信息帧
     * @param commandCode PN532 命令字（如 0x02 = GetFirmwareVersion）
     * @param params 命令参数（不含命令字本身）
     */
    fun encode(commandCode: Byte, params: ByteArray = ByteArray(0)): ByteArray {
        val pd = ByteArray(1 + params.size)
        pd[0] = commandCode
        params.copyInto(pd, 1)

        val tfiAndPd = ByteArray(1 + pd.size)
        tfiAndPd[0] = TFI_HOST_TO_PN532
        pd.copyInto(tfiAndPd, 1)

        val len = tfiAndPd.size
        require(len <= 255) { "payload 过长，需要使用扩展帧格式（本实现未支持）" }
        val lcs = ((0x100 - len) and 0xFF).toByte()

        var sum = 0
        for (b in tfiAndPd) sum += (b.toInt() and 0xFF)
        val dcs = ((0x100 - (sum and 0xFF)) and 0xFF).toByte()

        return byteArrayOf(PREAMBLE, START_CODE_1, START_CODE_2, len.toByte(), lcs) +
            tfiAndPd + byteArrayOf(dcs, POSTAMBLE)
    }

    /** 从 PN532->Host 的应答帧中取出 [responseCode, data...]，并校验帧完整性 */
    fun decode(frame: ByteArray): ByteArray {
        require(frame.size >= 6) { "帧长度不足: ${frame.size}" }
        require(frame[0] == PREAMBLE && frame[1] == START_CODE_1 && frame[2] == START_CODE_2) {
            "帧头不匹配"
        }
        val len = frame[3].toInt() and 0xFF
        val lcs = frame[4].toInt() and 0xFF
        require(((len + lcs) and 0xFF) == 0) { "LCS 校验失败" }
        require(frame.size >= 5 + len + 1) { "帧数据不完整" }

        val tfiAndPd = frame.copyOfRange(5, 5 + len)
        val dcs = frame[5 + len].toInt() and 0xFF
        var sum = 0
        for (b in tfiAndPd) sum += (b.toInt() and 0xFF)
        require(((sum + dcs) and 0xFF) == 0) { "DCS 校验失败" }
        require(tfiAndPd[0] == TFI_PN532_TO_HOST) { "TFI 不是来自 PN532 的应答" }

        return tfiAndPd.copyOfRange(1, tfiAndPd.size) // [responseCode, data...]
    }

    fun isAck(frame: ByteArray): Boolean =
        frame.size >= 6 && frame.copyOfRange(0, 6).contentEquals(ACK_FRAME)
}
