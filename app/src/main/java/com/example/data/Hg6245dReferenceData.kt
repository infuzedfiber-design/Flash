package com.example.data

import com.example.model.FlashChecklistItem
import com.example.model.FlashMethodGuide

object Hg6245dReferenceData {

    val preFlashChecklist: List<FlashChecklistItem> = listOf(
        FlashChecklistItem(
            id = "hw_rev",
            title = "Verify HG6245D Hardware & Flash Chip",
            detail = "Check the bottom sticker (PCB rev / RP26xx vs RP27xx / NAND vs SPI). Flashing an incompatible board revision `.bin` can brick the bootloader.",
            isCritical = true
        ),
        FlashChecklistItem(
            id = "backup_gpon",
            title = "Record PLDT GPON SN, LOID, PLOAM & VLAN",
            detail = "Save PON Serial, LOID, PLOAM password, MAC address, and WAN VLAN ID (commonly 1030) in the Backup Vault before cross-flashing.",
            isCritical = true
        ),
        FlashChecklistItem(
            id = "verify_bin",
            title = "Inspect Brazilian .bin Size & Checksum",
            detail = "Load the extracted `.bin` in the Firmware tab and verify SHA-256 and magic header (avoid zipped archives or truncated downloads)."
        ),
        FlashChecklistItem(
            id = "dump_mtd",
            title = "Backup Original MTD Partitions",
            detail = "If Telnet or UART is open, dump `mtd0`–`mtdN` (especially bootloader/factory/eeprom) before overwriting flash blocks."
        ),
        FlashChecklistItem(
            id = "unplug_fiber",
            title = "Disconnect Fiber Patch & Use Stable Power",
            detail = "Unplug the SC/APC fiber cable during flashing so OLT TR-069 provisioning does not interrupt or lock settings mid-flash."
        )
    )

    val telnetQuickCommands: List<Pair<String, String>> = listOf(
        "Partitions" to "cat /proc/mtd",
        "Kernel / CPU" to "uname -a && cat /proc/cpuinfo",
        "Memory" to "free -m",
        "Active Net" to "ifconfig",
        "Config Check" to "ls -la /fhconf /tmp"
    )

    val methodGuides: List<FlashMethodGuide> = listOf(
        FlashMethodGuide(
            id = "webui",
            title = "Method A · SuperAdmin Web Upgrade",
            badge = "Easiest (If Unlocked)",
            summary = "Works only if your PLDT HG6245D firmware allows unsigned or cross-region `.bin` uploads from the admin upgrade page.",
            prerequisites = listOf(
                "Connected to HG6245D LAN/Wi-Fi (192.168.1.1)",
                "SuperAdmin login credentials (not basic user)",
                "Valid extracted Brazilian `.bin` firmware image"
            ),
            steps = listOf(
                "Complete the Pre-Flash Checklist and save your GPON SN, LOID, and VLAN ID in the Backup Vault.",
                "Open http://192.168.1.1/fh in a browser and log in with SuperAdmin access.",
                "Navigate to Management / Firmware Upgrade and select the verified `.bin` file.",
                "Wait 3–5 minutes for reboot without unplugging power. Re-enter GPON/VLAN settings if cleared."
            ),
            caution = "Most newer PLDT HG6245D firmwares reject Brazilian `.bin` signatures in the Web UI. Do not force-power-off during write."
        ),
        FlashMethodGuide(
            id = "telnet_tftp",
            title = "Method B · Telnet + Local HTTP / TFTP",
            badge = "Recommended LAN Flow",
            summary = "Use this app's local HTTP or TFTP server to pull the Brazilian `.bin` directly into the modem's `/tmp` RAM over Telnet.",
            prerequisites = listOf(
                "Telnet enabled on HG6245D (port 23 OPEN in Port Probe)",
                "Phone & ONT on the same subnet (e.g. 192.168.1.x)",
                "Brazilian `.bin` selected and HTTP/TFTP server running in Tab 1"
            ),
            steps = listOf(
                "In Tab 1 (Firmware), select your `.bin` file and start the HTTP (8080) or TFTP (6969) server.",
                "In Tab 2 (Console), run Port Probe to verify port 23 is OPEN, then connect via Telnet.",
                "Inspect partition layout first with `cat /proc/mtd` and confirm enough free RAM (`free -m`).",
                "Copy the `wget` or `tftp` command from Tab 1 to download the `.bin` to `/tmp/fw.bin`, verify its `md5sum`, then write only to the target firmware MTD partition (never overwrite bootloader/factory calibration)."
            ),
            caution = "Writing to the wrong `mtd` index (such as `u-boot` or `factory`) will hard-brick the ONT and require a hardware SPI programmer."
        ),
        FlashMethodGuide(
            id = "uart_spi",
            title = "Method C · USB-UART (TTL) or CH341A SPI",
            badge = "Locked / Unbrick Path",
            summary = "Required when PLDT disabled Telnet and blocked Web UI upgrades, or when recovering a soft-bricked HG6245D.",
            prerequisites = listOf(
                "3.3V USB-to-TTL adapter (CH340/CP2102/FT232) or CH341A SPI programmer + SOIC8/WSON8 clip",
                "Phone USB-OTG cable (for adapter detection in Tab 2) or PC with flashrom / NeoProgrammer",
                "Modem opened safely with TX/RX/GND pins identified (do NOT connect 5V VCC)"
            ),
            steps = listOf(
                "Attach your USB-TTL or CH341A adapter via OTG to check chip detection in Tab 2's USB-OTG Inspector.",
                "For UART (115200 8N1): interrupt U-Boot on power-on, configure `ipaddr` and `serverip` to match this phone's LAN IP, and pull the image via TFTP.",
                "For CH341A SPI/NAND dump: always read and verify TWO identical full backups before erasing or flashing the Brazilian `.bin`.",
                "Restore original MAC, PON Serial, and calibration blocks if using a generic full dump."
            ),
            caution = "Always use 3.3V logic on FiberHome UART headers. Connecting 5V TTL or misaligning the SOIC clip can permanently damage the SoC or flash chip."
        )
    )
}
