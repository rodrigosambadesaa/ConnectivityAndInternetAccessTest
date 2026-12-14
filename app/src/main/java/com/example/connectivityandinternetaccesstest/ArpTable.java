/*
 * SPDX-License-Identifier: MIT
 */
package com.example.connectivityandinternetaccesstest;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Read-only access to the IPv4 neighbour table exposed by Android/Linux.
 *
 * <p>Android does not grant ordinary applications permission to send raw ARP
 * frames. Reading {@code /proc/net/arp} is therefore the portable diagnostic
 * available to an unprivileged application. An entry means that the kernel has
 * a neighbour-cache record; it is not proof of Internet access.</p>
 */
public final class ArpTable {
    public static final String DEFAULT_PATH = "/proc/net/arp";

    private ArpTable() {
        // Utility class.
    }

    /** Reads the system ARP table. */
    public static List<Entry> read() throws IOException {
        return read(DEFAULT_PATH);
    }

    /** Reads an ARP table from a path, primarily useful for diagnostics/tests. */
    public static List<Entry> read(String path) throws IOException {
        if (path == null || path.trim().isEmpty()) {
            throw new IllegalArgumentException("path must not be blank");
        }
        try (FileReader reader = new FileReader(path)) {
            return read(reader);
        }
    }

    /**
     * Parses Linux's ARP table format from a reader.
     *
     * <p>Malformed rows are ignored deliberately: procfs may be observed while
     * the kernel is changing the table. The returned list is immutable.</p>
     */
    public static List<Entry> read(Reader source) throws IOException {
        if (source == null) {
            throw new IllegalArgumentException("source == null");
        }

        List<Entry> entries = new ArrayList<>();
        BufferedReader reader = source instanceof BufferedReader
                ? (BufferedReader) source
                : new BufferedReader(source);
        String line;
        while ((line = reader.readLine()) != null) {
            Entry entry = parseLine(line);
            if (entry != null) {
                entries.add(entry);
            }
        }
        return Collections.unmodifiableList(entries);
    }

    /** Finds the first row for an exact IPv4 address, or {@code null}. */
    public static Entry findByIp(List<Entry> entries, String ipAddress) {
        if (entries == null || ipAddress == null) {
            return null;
        }
        for (Entry entry : entries) {
            if (ipAddress.equals(entry.getIpAddress())) {
                return entry;
            }
        }
        return null;
    }

    private static Entry parseLine(String line) {
        if (line == null) {
            return null;
        }
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("IP address")) {
            return null;
        }

        String[] columns = trimmed.split("\\s+");
        if (columns.length < 6
                || !isIpv4(columns[0])
                || !isMac(columns[3])
                || !isHex(columns[2])) {
            return null;
        }

        try {
            String flagsText = columns[2].toLowerCase(Locale.ROOT);
            if (flagsText.startsWith("0x")) {
                flagsText = flagsText.substring(2);
            }
            long flags = Long.parseLong(flagsText, 16);
            return new Entry(columns[0], columns[1], flags, columns[3], columns[4], columns[5]);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static boolean isIpv4(String value) {
        String[] octets = value.split("\\.", -1);
        if (octets.length != 4) {
            return false;
        }
        for (String octet : octets) {
            if (octet.isEmpty() || (octet.length() > 1 && octet.charAt(0) == '+')) {
                return false;
            }
            try {
                int number = Integer.parseInt(octet);
                if (number < 0 || number > 255) {
                    return false;
                }
            } catch (NumberFormatException ignored) {
                return false;
            }
        }
        return true;
    }

    private static boolean isMac(String value) {
        return value != null && value.matches("(?i)([0-9a-f]{2}:){5}[0-9a-f]{2}");
    }

    private static boolean isHex(String value) {
        return value != null && value.matches("(?i)(0x)?[0-9a-f]+");
    }

    /** Immutable representation of one Linux ARP table row. */
    public static final class Entry {
        private static final long ATF_COM = 0x2L;
        private static final long ATF_PERM = 0x4L;
        private static final long ATF_PUB = 0x8L;

        private final String ipAddress;
        private final String hardwareType;
        private final long flags;
        private final String macAddress;
        private final String mask;
        private final String device;

        private Entry(
                String ipAddress,
                String hardwareType,
                long flags,
                String macAddress,
                String mask,
                String device) {
            this.ipAddress = ipAddress;
            this.hardwareType = hardwareType;
            this.flags = flags;
            this.macAddress = macAddress.toLowerCase(Locale.ROOT);
            this.mask = mask;
            this.device = device;
        }

        public String getIpAddress() { return ipAddress; }
        public String getHardwareType() { return hardwareType; }
        public long getFlags() { return flags; }
        public String getMacAddress() { return macAddress; }
        public String getMask() { return mask; }
        public String getDevice() { return device; }
        public boolean isComplete() { return (flags & ATF_COM) != 0; }
        public boolean isPermanent() { return (flags & ATF_PERM) != 0; }
        public boolean isPublished() { return (flags & ATF_PUB) != 0; }

        @Override
        public String toString() {
            return "ArpEntry{" + ipAddress + " -> " + macAddress + ", device=" + device
                    + ", flags=0x" + Long.toHexString(flags) + '}';
        }
    }
}
