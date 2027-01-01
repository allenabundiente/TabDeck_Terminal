package com.tabdeck.omarchy.terminal

/** JNI bridge to libpty.so: one PTY session per app process. */
object NativePty {
    init {
        System.loadLibrary("pty")
    }

    /** Returns the master fd, or -1 on failure. */
    external fun open(
        exePath: String,
        argv: Array<String>,
        env: Array<String>,
        cwd: String,
        rows: Int,
        cols: Int,
    ): Int

    /** Reads up to [length] bytes into [buffer]. Returns 0 at EOF or on error. */
    external fun read(fd: Int, buffer: ByteArray, length: Int): Int

    /** Writes [length] bytes from [buffer] at [offset]. Returns bytes written or -1. */
    external fun write(fd: Int, buffer: ByteArray, offset: Int, length: Int): Int

    external fun resize(fd: Int, rows: Int, cols: Int)

    /** Blocks until the child exits; returns exit code, 128+signal, or -1. */
    external fun exitStatus(fd: Int): Int

    external fun close(fd: Int)
}
