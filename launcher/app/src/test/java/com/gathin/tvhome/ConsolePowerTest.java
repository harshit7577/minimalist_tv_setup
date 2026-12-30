package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class ConsolePowerTest {
    private static List<String> report(int power, int port) {
        return Arrays.asList(
                "    2: Connection{ mHardwareInfo: TvInputHardwareInfo {id=2, type=9, audio_addr=, hdmi_port=1, cable_connection_status=0}",
                "    TvInputHardwareInfo {id=5, type=9, audio_addr=, hdmi_port=4, cable_connection_status=0}",
                "    CEC: logical_address: 0x04 device_type: 4 vendor_id: 524358 display_name: PlayStation 5 power_status: "
                        + power + " cec version: 4 mId:4.Hdmi device type:0.physical_address: 0x4000 port_id: " + port);
    }

    @Test
    public void onlyTheConsolesOwnPortAndOnlyWhenOn() {
        assertEquals(true, ConsolePower.parse(report(0, 4), "5"));
        assertEquals(true, ConsolePower.parse(report(2, 4), "5"));
        assertEquals(false, ConsolePower.parse(report(1, 4), "5"));
        assertEquals(false, ConsolePower.parse(report(-1, 4), "5"));
        assertEquals(false, ConsolePower.parse(report(0, 1), "5"));
        assertNull(ConsolePower.parse(report(0, 4), "7"));
    }
}
