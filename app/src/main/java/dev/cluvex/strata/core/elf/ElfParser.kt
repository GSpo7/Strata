package dev.cluvex.strata.core.elf

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset

data class ElfHeader(
    val bits: Int,
    val littleEndian: Boolean,
    val type: Int,
    val machine: Int,
    val entry: Long,
    val programHeaders: Int,
    val sectionHeaders: Int,
    val sectionNames: Int,
)

data class ElfSection(
    val index: Int,
    val name: String,
    val type: Int,
    val flags: Long,
    val address: Long,
    val offset: Long,
    val size: Long,
    val link: Int,
    val info: Int,
    val entrySize: Long,
)

data class ElfSymbol(
    val name: String,
    val value: Long,
    val size: Long,
    val bind: Int,
    val type: Int,
    val visibility: Int,
    val section: Int,
    val dynamic: Boolean,
) {
    val imported: Boolean get() = section == 0
    val bindName: String get() = when (bind) {
        0 -> "LOCAL"
        1 -> "GLOBAL"
        2 -> "WEAK"
        else -> "BIND$bind"
    }
    val typeName: String get() = when (type) {
        0 -> "NOTYPE"
        1 -> "OBJECT"
        2 -> "FUNC"
        3 -> "SECTION"
        4 -> "FILE"
        5 -> "COMMON"
        6 -> "TLS"
        10 -> "IFUNC"
        else -> "TYPE$type"
    }
}

data class ElfString(val offset: Long, val text: String)

data class ElfInfo(
    val header: ElfHeader,
    val sections: List<ElfSection>,
    val symbols: List<ElfSymbol>,
    val strings: List<ElfString>,
)

object ElfParser {

    private const val SHN_UNDEF = 0
    private const val SHT_SYMTAB = 2
    private const val SHT_STRTAB = 3
    private const val SHT_DYNSYM = 11

    fun parse(file: File): ElfInfo = RandomAccessFile(file, "r").use { raf -> parse(raf) }

    fun parse(raf: RandomAccessFile): ElfInfo {
        val magic = ByteArray(16)
        raf.readFully(magic)
        require(magic[0] == 0x7f.toByte() && magic[1] == 'E'.code.toByte() && magic[2] == 'L'.code.toByte() && magic[3] == 'F'.code.toByte()) {
            "Not an ELF file"
        }
        val bits = when (magic[4].toInt()) {
            1 -> 32
            2 -> 64
            else -> throw IllegalArgumentException("Unknown ELF class")
        }
        val little = when (magic[5].toInt()) {
            1 -> true
            2 -> false
            else -> throw IllegalArgumentException("Unknown ELF byte order")
        }
        val order = if (little) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN
        val headerBytes = read(raf, 0, if (bits == 64) 64 else 52)
        val header = ByteBuffer.wrap(headerBytes).order(order)
        header.position(16)
        val type = header.short.toInt() and 0xffff
        val machine = header.short.toInt() and 0xffff
        header.int
        val entry: Long
        val phoff: Long
        val shoff: Long
        val phentsize: Int
        val phnum: Int
        val shentsize: Int
        val shnum: Int
        val shstrndx: Int
        if (bits == 64) {
            entry = header.long
            phoff = header.long
            shoff = header.long
            header.int
            header.short
            phentsize = header.short.toInt() and 0xffff
            phnum = header.short.toInt() and 0xffff
            shentsize = header.short.toInt() and 0xffff
            shnum = header.short.toInt() and 0xffff
            shstrndx = header.short.toInt() and 0xffff
        } else {
            entry = header.int.toLong() and 0xffffffffL
            phoff = header.int.toLong() and 0xffffffffL
            shoff = header.int.toLong() and 0xffffffffL
            header.int
            header.short
            phentsize = header.short.toInt() and 0xffff
            phnum = header.short.toInt() and 0xffff
            shentsize = header.short.toInt() and 0xffff
            shnum = header.short.toInt() and 0xffff
            shstrndx = header.short.toInt() and 0xffff
        }
        val sections = ArrayList<ElfSection>()
        if (shoff > 0 && shnum > 0 && shentsize > 0) {
            val raw = read(raf, shoff, (shnum.toLong() * shentsize).toInt())
            val buf = ByteBuffer.wrap(raw).order(order)
            repeat(shnum) { index ->
                val base = index * shentsize
                buf.position(base)
                val nameIdx = buf.int
                val shType = buf.int
                val flags: Long
                val addr: Long
                val offset: Long
                val size: Long
                val link: Int
                val info: Int
                val alignment: Long
                val entrySize: Long
                if (bits == 64) {
                    flags = buf.long
                    addr = buf.long
                    offset = buf.long
                    size = buf.long
                    link = buf.int
                    info = buf.int
                    alignment = buf.long
                    entrySize = buf.long
                } else {
                    flags = buf.int.toLong() and 0xffffffffL
                    addr = buf.int.toLong() and 0xffffffffL
                    offset = buf.int.toLong() and 0xffffffffL
                    size = buf.int.toLong() and 0xffffffffL
                    link = buf.int
                    info = buf.int
                    alignment = buf.int.toLong() and 0xffffffffL
                    entrySize = buf.int.toLong() and 0xffffffffL
                }
                sections += ElfSection(index, "", shType, flags, addr, offset, size, link, info, entrySize)
            }
        }
        val shstr = sections.getOrNull(shstrndx)
        val shstrBytes = shstr?.let { runCatching { read(raf, it.offset, it.size.toInt()) }.getOrNull() }
        if (shstrBytes != null) {
            for (i in sections.indices) {
                val raw = read(raf, shoff + i.toLong() * shentsize, 4)
                val nameIdx = ByteBuffer.wrap(raw).order(order).int
                sections[i] = sections[i].copy(name = cString(shstrBytes, nameIdx))
            }
        }
        val symbols = ArrayList<ElfSymbol>()
        for (section in sections) {
            if (section.type != SHT_SYMTAB && section.type != SHT_DYNSYM) continue
            if (section.size <= 0 || section.size > 64L * 1024 * 1024) continue
            val strtab = sections.getOrNull(section.link) ?: continue
            val strings = runCatching { read(raf, strtab.offset, strtab.size.toInt()) }.getOrNull() ?: continue
            val entrySize = section.entrySize.takeIf { it > 0 }?.toInt() ?: if (bits == 64) 24 else 16
            val count = (section.size / entrySize).toInt().coerceAtMost(200_000)
            val raw = runCatching { read(raf, section.offset, (count.toLong() * entrySize).toInt()) }.getOrNull() ?: continue
            val buf = ByteBuffer.wrap(raw).order(order)
            for (i in 0 until count) {
                buf.position(i * entrySize)
                val nameIdx = buf.int
                val info: Int
                val other: Int
                val shndx: Int
                val value: Long
                val symSize: Long
                if (bits == 64) {
                    info = buf.get().toInt() and 0xff
                    other = buf.get().toInt() and 0xff
                    shndx = buf.short.toInt() and 0xffff
                    value = buf.long
                    symSize = buf.long
                } else {
                    value = buf.int.toLong() and 0xffffffffL
                    symSize = buf.int.toLong() and 0xffffffffL
                    info = buf.get().toInt() and 0xff
                    other = buf.get().toInt() and 0xff
                    shndx = buf.short.toInt() and 0xffff
                }
                if (nameIdx <= 0) continue
                val name = cString(strings, nameIdx)
                if (name.isEmpty()) continue
                symbols += ElfSymbol(
                    name = name,
                    value = value,
                    size = symSize,
                    bind = (info shr 4) and 0xf,
                    type = info and 0xf,
                    visibility = other and 0x3,
                    section = if (shndx == SHN_UNDEF) 0 else shndx,
                    dynamic = section.type == SHT_DYNSYM,
                )
            }
        }
        val textStrings = ArrayList<ElfString>()
        val seen = HashSet<String>()
        for (section in sections) {
            if (section.size <= 0 || section.size > 64L * 1024 * 1024) continue
            val scan = section.type == SHT_STRTAB || section.name == ".rodata" || section.name == ".data" ||
                section.name == ".comment" || section.name.startsWith(".rodata.")
            if (!scan) continue
            val bytes = runCatching { read(raf, section.offset, section.size.toInt()) }.getOrNull() ?: continue
            var start = -1
            for (i in bytes.indices) {
                val b = bytes[i].toInt() and 0xff
                val printable = b in 0x20..0x7e
                if (printable) {
                    if (start < 0) start = i
                } else {
                    if (start >= 0 && i - start >= 4) {
                        val text = String(bytes, start, i - start, Charsets.US_ASCII)
                        if (seen.add(text) && textStrings.size < 10_000) {
                            textStrings += ElfString(section.offset + start, text)
                        }
                    }
                    start = -1
                }
            }
            if (start >= 0 && bytes.size - start >= 4) {
                val text = String(bytes, start, bytes.size - start, Charsets.US_ASCII)
                if (seen.add(text) && textStrings.size < 10_000) textStrings += ElfString(section.offset + start, text)
            }
        }
        return ElfInfo(
            header = ElfHeader(
                bits = bits,
                littleEndian = little,
                type = type,
                machine = machine,
                entry = entry,
                programHeaders = phnum,
                sectionHeaders = shnum,
                sectionNames = shstrndx,
            ),
            sections = sections,
            symbols = symbols.distinctBy { Triple(it.name, it.section, it.dynamic) },
            strings = textStrings,
        )
    }

    private fun read(raf: RandomAccessFile, offset: Long, length: Int): ByteArray {
        val bytes = ByteArray(length)
        raf.seek(offset)
        raf.readFully(bytes)
        return bytes
    }

    private fun cString(bytes: ByteArray, offset: Int): String {
        if (offset < 0 || offset >= bytes.size) return ""
        var end = offset
        while (end < bytes.size && bytes[end].toInt() != 0) end++
        return String(bytes, offset, end - offset, Charsets.UTF_8)
    }
}
