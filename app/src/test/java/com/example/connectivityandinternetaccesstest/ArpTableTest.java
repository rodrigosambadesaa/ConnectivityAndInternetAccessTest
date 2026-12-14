package com.example.connectivityandinternetaccesstest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.StringReader;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class ArpTableTest {
    @Test
    public void parsesRowsAndFlags() throws Exception {
        String table = "IP address       HW type     Flags       HW address            Mask     Device\n"
                + "192.168.1.1     0x1         0x0         AA:BB:CC:DD:EE:FF     *        wlan0\n"
                + "192.168.1.20    0x1         0x6         11:22:33:44:55:66     *        eth0\n";

        List<ArpTable.Entry> entries = ArpTable.read(new StringReader(table));

        assertEquals(2, entries.size());
        assertEquals("aa:bb:cc:dd:ee:ff", entries.get(0).getMacAddress());
        assertFalse(entries.get(0).isComplete());
        assertTrue(entries.get(1).isComplete());
        assertTrue(entries.get(1).isPermanent());
        assertEquals("eth0", entries.get(1).getDevice());
    }

    @Test
    public void ignoresHeaderEmptyAndMalformedRows() throws Exception {
        String table = "\n"
                + "IP address HW type Flags HW address Mask Device\n"
                + "not-an-ip 0x1 0x2 00:11:22:33:44:55 * wlan0\n"
                + "10.0.0.2 0x1 0x2 malformed * wlan0\n"
                + "10.0.0.3 0x1 0xZZ 00:11:22:33:44:55 * wlan0\n";

        assertTrue(ArpTable.read(new StringReader(table)).isEmpty());
    }

    @Test
    public void findsExactIpAndReturnsNullWhenMissing() throws Exception {
        List<ArpTable.Entry> entries = ArpTable.read(new StringReader(
                "10.0.0.1 0x1 0x2 00:11:22:33:44:55 * wlan0\n"));

        ArpTable.Entry entry = ArpTable.findByIp(entries, "10.0.0.1");
        assertNotNull(entry);
        assertEquals("10.0.0.1", entry.getIpAddress());
        assertNull(ArpTable.findByIp(entries, "10.0.0.2"));
        assertNull(ArpTable.findByIp(Collections.emptyList(), null));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNullReader() throws Exception {
        ArpTable.read((java.io.Reader) null);
    }
}
