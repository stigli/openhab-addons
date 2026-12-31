/*
 * Copyright (c) 2010-2026 Contributors to the openHAB project
 *
 * See the NOTICE file(s) distributed with this work for additional
 * information.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package org.openhab.binding.hdl.internal.device;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;
import org.openhab.binding.hdl.internal.handler.HdlPacket;
import org.openhab.core.library.types.DecimalType;

/**
 * Tests for {@link MS08}'s sensor status parsing, using packets captured from a real MS08Mn.2C - guards
 * a historical bug where the automatic broadcast's brightness bytes were swapped, publishing 256 times
 * the real value.
 *
 * @author stigla - Initial contribution
 */
@NonNullByDefault
class MS08Test {

    private static MS08 newDevice() {
        DeviceConfiguration config = DeviceConfiguration.create("1", 1, 51, DeviceType.MS08Mn_2C);
        return new MS08(config);
    }

    private static HdlPacket broadcast(int brightnessHigh, int brightnessLow) {
        HdlPacket p = new HdlPacket();
        p.commandType = CommandType.Broadcast_Sensors_Status_Automatically;
        p.data = new byte[] { 0x31, (byte) brightnessHigh, (byte) brightnessLow, 0, 0, 0, 0, 0 };
        return p;
    }

    private static HdlPacket response(int brightnessHigh, int brightnessLow) {
        HdlPacket p = new HdlPacket();
        p.commandType = CommandType.Response_Read_Sensors_Status;
        p.data = new byte[] { (byte) 0xF8, 0x31, (byte) brightnessHigh, (byte) brightnessLow, 0, 0, 0, 0, 0 };
        return p;
    }

    private static void assertReading(MS08 device, double temperature, double brightness) {
        DecimalType actualTemperature = device.getTemperatureValue();
        DecimalType actualBrightness = device.getBrightnessValue();
        assertNotNull(actualTemperature);
        assertNotNull(actualBrightness);
        assertEquals(temperature, actualTemperature.doubleValue());
        assertEquals(brightness, actualBrightness.doubleValue());
    }

    @Test
    void parsesCapturedBroadcast() {
        MS08 device = newDevice();
        device.treatHDLPacketForDevice(broadcast(0x00, 0x0B));
        assertReading(device, 29, 11);
    }

    @Test
    void parsesCapturedResponse() {
        MS08 device = newDevice();
        device.treatHDLPacketForDevice(response(0x00, 0x0B));
        assertReading(device, 29, 11);
    }

    @Test
    void broadcastAndResponseAgreeAboveOneByte() {
        MS08 device = newDevice();
        device.treatHDLPacketForDevice(broadcast(0x01, 0xF4));
        assertReading(device, 29, 500);
        device.treatHDLPacketForDevice(response(0x01, 0xF4));
        assertReading(device, 29, 500);
    }
}
