// A single disk request: when it arrived and which track it is on.
// Time is measured in the same units as the simulator (timePerTrack scales head movement).
public record Request(double time, int track) implements Comparable<Request> {
    // Earlier arrival sorts first; used by the heuristics to break ties.
    @Override
    public int compareTo(Request other) {
        return Double.compare(this.time, other.time);
    }
}
