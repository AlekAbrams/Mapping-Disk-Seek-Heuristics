import java.util.*;

public class Heuristics {

    //first come first served.
    public Request fcfs(List<Request> requests) {
        if (requests.isEmpty()){
            return null;
        }

        Request first = requests.get(0);

        for (Request req : requests) {
            if (req.compareTo(first) < 0){ 
                first = req;
            }
        }
        return first;
    }

    // Shortest seek time first. Ties in distance go to the earlier arrival.
    public Request sstf(List<Request> requests, double currTrack) {
        Request closest = null;
        double bestDist = Double.MAX_VALUE;

        for (Request req : requests) {
            double dist = Math.abs(currTrack - req.track());
            if (dist < bestDist || (dist == bestDist && req.compareTo(closest) < 0)) {
                bestDist = dist;
                closest = req;
            }
        }
        return closest;
    }

    // LOOK
    // Returns null if nothing in that direction
    // Ties on the same track go to the earlier arrival.
    public Request look(List<Request> requests, double currTrack, boolean goingLeft) {
        Request best = null;

        for (Request req : requests) {
            int track = req.track();
            if (goingLeft) {
                if (track <= currTrack && (best == null || track > best.track() || (track == best.track() && req.compareTo(best) < 0))) {
                    best = req;
                }
            } 
            else {
                if (track >= currTrack && (best == null || track < best.track() || (track == best.track() && req.compareTo(best) < 0))) {
                    best = req;
                }
            }
        }
        return best;
    }


    // C-LOOK
    // Ties on the same track go to the earlier arrival.
    public Request cLook(List<Request> requests, double currTrack, boolean goingLeft) {
        Request best = null;

        for (Request req : requests) {
            int track = req.track();
            if (goingLeft) {
                if (track <= currTrack && (best == null || track < best.track() || (track == best.track() && req.compareTo(best) < 0))) {
                    best = req;
                }
            } 
            else {
                if (track >= currTrack && (best == null || track < best.track() || (track == best.track() && req.compareTo(best) < 0))) {
                    best = req;
                }
            }
        }
        return best;
    }

    // Assumes ALL requests are passed in as pending
    // and the caller removes each served request before the next call.
    public Request optimal(List<Request> requests, double currTrack) {
        if (requests.isEmpty()) return null;

        int min = Integer.MAX_VALUE; 
        int max = Integer.MIN_VALUE;
        for (Request req : requests) {
            min = Math.min(min, req.track());
            max = Math.max(max, req.track());
        }

        // go to the nearer end first
        boolean goingLeft = (currTrack - min) <= (max - currTrack);

        Request next = look(requests, currTrack, goingLeft);
        if (next == null) {
            next = look(requests, currTrack, !goingLeft);
        }
        return next;
    }
}