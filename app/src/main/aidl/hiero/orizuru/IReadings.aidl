package hiero.orizuru;

/** Runs as the adb shell user. It only returns fixed readings and takes no commands. */
interface IReadings {
    /** Called by Porter to end the process. The number is Porter's. */
    void destroy() = 16777114;

    /** Three entries, null when unreadable: first line of /proc/stat, GPU busy text, hottest CPU sensor in thousandths of a degree. */
    String[] read() = 1;
}
