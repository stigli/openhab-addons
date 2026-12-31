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
import org.openhab.core.library.types.StopMoveType;

/**
 * Tests for {@link MS08}'s sensor status parsing, using packets captured from a real MS08Mn.2C - guards
 * two historical bugs in the automatic broadcast: swapped brightness bytes, publishing 256 times the real
 * value, and motion read from the wrong byte, publishing STOP while the sensor reported motion.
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

    @Test
    void capturedBroadcastKeepsMotionReportedByResponse() {
        MS08 device = newDevice();
        HdlPacket response = new HdlPacket();
        response.commandType = CommandType.Response_Read_Sensors_Status;
        response.data = new byte[] { (byte) 0xF8, 0x32, 0x00, 0x08, 0x01, 0, 0, 0, 0 };
        device.treatHDLPacketForDevice(response);
        assertEquals(StopMoveType.MOVE, device.getMotionSensorValue());

        HdlPacket broadcast = new HdlPacket();
        broadcast.commandType = CommandType.Broadcast_Sensors_Status_Automatically;
        broadcast.data = new byte[] { 0x31, 0x00, 0x0B, 0x01, 0, 0, 0, 0 };
        device.treatHDLPacketForDevice(broadcast);
        assertEquals(StopMoveType.MOVE, device.getMotionSensorValue());
    }

    @Test
    void capturedBroadcastWithoutMotionReportsStop() {
        MS08 device = newDevice();
        device.treatHDLPacketForDevice(broadcast(0x00, 0x0B));
        assertEquals(StopMoveType.STOP, device.getMotionSensorValue());
    }
}
