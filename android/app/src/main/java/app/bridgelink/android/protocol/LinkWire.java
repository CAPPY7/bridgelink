package app.bridgelink.android.protocol;

/** How a frame leaves the phone. The real link writes the socket. Tests pass a recording wire. */
public interface LinkWire {
    void write(byte[] framed) throws Exception;

    /** How long a file send waits for the Mac's resume offset. The socket wire waits. A test wire can return 0. */
    default long haveWaitMs() {
        return 800L;
    }
}
