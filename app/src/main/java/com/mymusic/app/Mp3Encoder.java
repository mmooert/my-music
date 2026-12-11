package com.mymusic.app;

import java.io.IOException;
import java.io.OutputStream;

/** Turns 16-bit sound into an MP3 file, with the song name, creator and cover inside it. */
public final class Mp3Encoder implements AutoCloseable {
    static { System.loadLibrary("mymusiclame"); }

    private static native long nativeInit(int sampleRate, int channels, int kbps, String title, String artist, String album, String genre, byte[] cover);
    private static native int nativeEncode(long h, short[] pcm, int samplesPerChannel, int channels, byte[] out);
    private static native int nativeFlush(long h, byte[] out);
    private static native void nativeClose(long h);

    private long handle;
    private final int channels;
    private final OutputStream out;
    private byte[] buf = new byte[64 * 1024];
    private int coverRoom;

    public Mp3Encoder(int sampleRate, int channels, int kbps, String title, String artist, String album, String genre, byte[] cover, OutputStream out) throws IOException {
        this.channels = Math.min(Math.max(channels, 1), 2);
        this.out = out;
        coverRoom = (cover == null ? 0 : cover.length) + 32 * 1024; // the tag with the cover comes out with the first sound
        handle = nativeInit(sampleRate, this.channels, kbps, title, artist, album, genre, cover);
        if (handle == 0) throw new IOException("MP3 encoder could not start");
    }

    /** pcm: 16-bit samples, interleaved if stereo; count = number of shorts in pcm to use. */
    public void encode(short[] pcm, int count) throws IOException {
        int perChannel = count / channels;
        if (perChannel <= 0) return;
        int need = (int) (1.25 * perChannel + 7200) + coverRoom; // room for the tag + cover on the first call
        if (buf.length < need) buf = new byte[need];
        int n = nativeEncode(handle, pcm, perChannel, channels, buf);
        if (n < 0) throw new IOException("MP3 encoding failed (" + n + ")");
        if (n > 0) out.write(buf, 0, n);
        coverRoom = 16 * 1024; // the cover is out now
    }

    public void finish() throws IOException {
        if (buf.length < 16 * 1024) buf = new byte[16 * 1024];
        int n = nativeFlush(handle, buf);
        if (n > 0) out.write(buf, 0, n);
        out.flush();
    }

    @Override public void close() {
        if (handle != 0) { nativeClose(handle); handle = 0; }
    }
}
