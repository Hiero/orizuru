package hiero.orizuru;

/** Runs as the adb shell user. It returns fixed readings and can turn the screen off. It takes no other commands. */
interface IReadings {
    /** Called by Porter to end the process. The number is Porter's. */
    void destroy() = 16777114;

    /** Three entries, null when unreadable: first line of /proc/stat, GPU busy text, hottest CPU sensor in thousandths of a degree. */
    String[] read() = 1;

    /** Turns the screen off, which locks the phone. The fingerprint keeps working. */
    boolean lock() = 2;
}
