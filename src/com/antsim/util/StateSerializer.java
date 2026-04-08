package com.antsim.util;

import com.antsim.model.SimulationState;

import java.io.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Utility for serializing and deserializing simulation states.
 * Supports compression for efficient storage of large simulation states.
 */
public class StateSerializer {

    /**
     * Serialize simulation state to a file with compression
     */
    public static void serialize(SimulationState state, String filename) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(filename);
             GZIPOutputStream gzos = new GZIPOutputStream(fos);
             ObjectOutputStream oos = new ObjectOutputStream(gzos)) {

            oos.writeObject(state);
            oos.flush();
        }
    }

    /**
     * Deserialize simulation state from a file
     */
    public static SimulationState deserialize(String filename) throws IOException, ClassNotFoundException {
        try (FileInputStream fis = new FileInputStream(filename);
             GZIPInputStream gzis = new GZIPInputStream(fis);
             ObjectInputStream ois = new ObjectInputStream(gzis)) {

            return (SimulationState) ois.readObject();
        }
    }

    /**
     * Serialize to byte array (for in-memory storage or network transmission)
     */
    public static byte[] serializeToBytes(SimulationState state) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzos = new GZIPOutputStream(baos);
             ObjectOutputStream oos = new ObjectOutputStream(gzos)) {

            oos.writeObject(state);
            oos.flush();
        }
        return baos.toByteArray();
    }

    /**
     * Deserialize from byte array
     */
    public static SimulationState deserializeFromBytes(byte[] data)
            throws IOException, ClassNotFoundException {
        try (ByteArrayInputStream bais = new ByteArrayInputStream(data);
             GZIPInputStream gzis = new GZIPInputStream(bais);
             ObjectInputStream ois = new ObjectInputStream(gzis)) {

            return (SimulationState) ois.readObject();
        }
    }
}