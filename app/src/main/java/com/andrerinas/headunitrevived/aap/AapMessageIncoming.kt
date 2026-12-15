package com.andrerinas.headunitrevived.aap

import com.andrerinas.headunitrevived.aap.protocol.Channel
import com.andrerinas.headunitrevived.aap.protocol.MsgType
import com.andrerinas.headunitrevived.utils.AppLog

internal class AapMessageIncoming(header: EncryptedHeader, ba: ByteArrayWithLimit)
    : AapMessage(header.chan, header.flags.toByte(), typeOf(ba), calcOffset(header), ba.limit, ba.data) {

    internal class EncryptedHeader {

        var chan: Int = 0
        var flags: Int = 0
        var enc_len: Int = 0
        var msg_type: Int = 0
        var buf = ByteArray(SIZE)

        fun decode() {
            this.chan = buf[0].toInt()
            this.flags = buf[1].toInt()

            // Encoded length of bytes to be decrypted (minus 4/8 byte headers)
            this.enc_len = Utils.bytesToInt(buf, 2, true)
        }

        companion object {
            const val SIZE = 4
        }

    }

    companion object {

        fun decrypt(header: EncryptedHeader, offset: Int, buf: ByteArray, ssl: AapSsl): AapMessage? {
            if (header.flags and 0x08 != 0x08) {
                AppLog.e("WRONG FLAG: enc_len: %d  chan: %d %s flags: 0x%02x  msg_type: 0x%02x %s",
                        header.enc_len, header.chan, Channel.name(header.chan), header.flags, header.msg_type, MsgType.name(header.msg_type, header.chan))
                return null
            }

            val ba = ssl.decrypt(offset, header.enc_len, buf) ?: return null

            // Only a message with flag bit 0x01 (a frame's first or only fragment) carries the
            // 2-byte type. A video frame's middle (0x08) or last (0x0A) fragment carries raw
            // bytes, and a last fragment of a single byte is legal whenever the access unit's
            // size mod 16384 is 1; dropping it cost the frame and every P-frame after it (seen
            // in our own ride logs, about once an hour). AapVideo appends those fragments from
            // offset 0. Other channels keep the old guard: their fragment handling was not
            // checked. Ported from Open Headunit b2975093.
            val untypedVideoFragment = header.chan == Channel.ID_VID && (header.flags and 0x01) == 0
            if (ba.limit < 2 && !untypedVideoFragment) {
                AppLog.e("Decrypted payload too short: " + ba.limit)
                return null
            }

            val msg = AapMessageIncoming(header, ba)

            if (AppLog.LOG_VERBOSE) {
                AppLog.d("RECV: %s", msg.toString())
            }
            return msg
        }

        /**
         * The 2-byte message type, or -1 for a payload too short to hold one (an untyped video
         * fragment). Not 0: AapMessageHandlerType acks a video message whose type reads 0 or 1,
         * and a frame must not be acked twice.
         */
        private fun typeOf(ba: ByteArrayWithLimit): Int =
            if (ba.limit >= 2) Utils.bytesToInt(ba.data, 0, true) else -1

        fun calcOffset(header: EncryptedHeader): Int {
            return 2
        }
    }
}
