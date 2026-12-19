// Simulates the heuristics from disk seek when given a heuristic and a list of requests.
//main

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Which disk-scheduling heuristic to run.
// Optimal cheats, it sees all the heuristics at t=0
enum Heuristic { FCFS, SSTF, LOOK, C_LOOK, OPTIMAL }

// All the heuristics should be consistent
// given the available requests, where the head is, and which direction the head is moving, return where to go.
@FunctionalInterface
interface HeuristicFn {
    Request next(List<Request> pending, double head, int direction);
}

// This is how we get the data out of the sim
record SimResult(double totalSeek, double avgWait, double maxWait, double endTime) {}

// re-runs the heuristic every time a request arrives or a request is completed.
class Simulator {
    //method for logging information to a trace for the csv later
    static void log(PrintWriter trace, String label, String kind, double time, double track) {
        if (trace != null) {
            trace.println(label + "," + kind + "," + time + "," + track);
        }    
    }
    
    static SimResult run(List<Request> all, HeuristicFn fn, int startTrack, double timePerTrack, PrintWriter trace, String label) {
        List<Request> pending = new ArrayList<>();
        int nextArrival = 0; // index of the next request not yet "made", even though the array of requests has already been produced
        double t = 0;
        double head = startTrack;
        double totalSeek = 0;
        double totalWait = 0;
        double maxWait = 0;
        int dir = 1;
        int done = 0;

        //logs for animation
        log(trace, label, "head", 0, head);
        for (Request r : all){
            log(trace, label, "arrive", r.time(), r.track());
        }

        while (done < all.size()) {
            // Add every request whose time has come
            // this is essentially how we control which requests have come in
            // We don't want to run the random request generator in parallel
            while (nextArrival < all.size() && all.get(nextArrival).time() <= t) {
                pending.add(all.get(nextArrival));
                nextArrival++;
            }

            // if theres no requests skip ahead to the next arrival
            if (pending.isEmpty()) {
                t = all.get(nextArrival).time();
                log(trace, label, "head", t, head);
                continue;
            }

            // Ask the heuristic where to go
            Request target = fn.next(pending, head, dir);
            if (target == null) {
                // C-LOOK spring return: head snaps to the highest possible track.
                // Would be cleaner if this was in the Heuristics.java but the way it's set up Heuristics is just the brain
                // It can't actually make the jump itself, so we have to have this little segment here
                head = RequestGenerator.TRACKS - 1;
                target = fn.next(pending, head, dir);
            }
            // now that we know where to go next we get the direction we're going
            double dist = Math.abs(target.track() - head);
            if (target.track() > head) {
                dir = 1;
            } else if (target.track() < head) {
                dir = -1;
            }
            // is a new request going to show up partway through our move?
            double reachTime = t + dist * timePerTrack;
            double nextArrivalTime;
            if (nextArrival < all.size()) {
                nextArrivalTime = all.get(nextArrival).time();
            } else {
                nextArrivalTime = Double.POSITIVE_INFINITY;
            }
            // if a new request shows up mid-move we need to re-run the heuristic
            if (nextArrivalTime < reachTime) {
                double moved = (nextArrivalTime - t) / timePerTrack;
                head += dir * moved;
                totalSeek += moved;
                t = nextArrivalTime;

                //need to log the arm moveement for the partial move
                log(trace, label, "head", t, head);

            } else {
                // Yay we reached the target
                head = target.track();
                totalSeek += dist;
                t = reachTime;

                //This is for a clean, completed move that doesn't get interrupted like above
                log(trace, label, "head", t, head);
                log(trace, label, "served", t, head);
                // update all the data for going out and say we're done with another request
                pending.remove(target);
                double wait = t - target.time();
                totalWait += wait;
                maxWait = Math.max(maxWait, wait);
                done++;
            }
        }
        return new SimResult(totalSeek, totalWait / all.size(), maxWait, t);
    }
}


public class Main {
    public static void main(String[] args) throws IOException {
        // Turn key-value pairs into a map
        Map<String, String> opts = new HashMap<>();
        for (String a : args) {
            String[] kv = a.split("=", 2);
            // if the user inputs an argument that doesn't fit what needs to be inputted to run, we have to throw an error
            if (kv.length != 2) {
                System.err.println("Bad argument: " + a + "  (expected key=value)");
                System.exit(1);
            }
            opts.put(kv[0].toLowerCase(), kv[1]);
        }

        // Reads each setting, default is totally random if it's missing
        // Reads based on key-value pairs so position doesn't matter in the arg (I hate it when I have to remember which position it's so annoying)
        String heuristicArg = opts.getOrDefault("heuristic", "fcfs").toUpperCase();
        GlobalSpread g      = GlobalSpread.valueOf(opts.getOrDefault("global", "uniform").toUpperCase());
        LocalSpread l       = LocalSpread.valueOf(opts.getOrDefault("local", "random").toUpperCase());
        int n               = Integer.parseInt(opts.getOrDefault("n", "1000"));
        double spread       = Double.parseDouble(opts.getOrDefault("spread", "5"));
        double gapIn        = Double.parseDouble(opts.getOrDefault("gapin", "1"));
        double gapOut       = Double.parseDouble(opts.getOrDefault("gapout", "1"));
        double timePerTrack = Double.parseDouble(opts.getOrDefault("timepertrack", "1"));
        long seed           = Long.parseLong(opts.getOrDefault("seed", "42"));
        int startTrack      = Integer.parseInt(opts.getOrDefault("start", "50"));

        // Differentiates between a cluster range and a cluster size
        // for example cluster=3-8 is a range and cluster=5 is a size
        //if you want the range to be set as one specific value just set both to be the same, like 8-8
        String[] c = opts.getOrDefault("cluster", "1").split("-");
        int minCluster = Integer.parseInt(c[0]);
        int maxCluster = Integer.parseInt(c[c.length - 1]);

        // determine which heuristic to run, all for all of them
        List<Heuristic> toRun = new ArrayList<>();
        if (heuristicArg.equals("ALL")) {
            toRun.addAll(List.of(Heuristic.values()));
        } else {
            toRun.add(Heuristic.valueOf(heuristicArg));
        }

        // Generate the requests, every heuristic goes over the same list
        // Ensures fairness, no point if using different lists then our data would be all over the place
        //using a seed so we can replicate the results later
        RequestGenerator gen = new RequestGenerator(seed);
        List<Request> reqs = gen.generate(n, g, l, minCluster, maxCluster, spread, gapIn, gapOut);

        System.out.printf("global=%s local=%s cluster=%d-%d spread=%.1f gapin=%.2f gapout=%.2f n=%d seed=%d%n",
                g, l, minCluster, maxCluster, spread, gapIn, gapOut, n, seed);

        // CSV
        PrintWriter csv = null;
        String csvPath = opts.get("csv");
        if (csvPath != null) {
            csv = new PrintWriter(new FileWriter(csvPath, true));
            csv.println("heuristic,global,local,cluster_min,cluster_max,spread,gapin,gapout,timepertrack,start,n,seed,total_seek,avg_wait,max_wait,end_time");
        }

        //Creates trace that will keep track of the animation via the logs
        PrintWriter trace = null;
        String tracePath = opts.get("trace");
        if (tracePath != null) {
            trace = new PrintWriter(new FileWriter(tracePath));
            trace.println("heuristic,kind,time,track");
        }

        // Runs heuristics, usually I just run all it's pretty fast, doesn't take that long to run unless your n is super massive
        for (Heuristic h : toRun) {
            Heuristics hs = new Heuristics();
            HeuristicFn fn;
            if (h == Heuristic.FCFS) {
                fn = (pending, head, dir) -> hs.fcfs(pending);
            } else if (h == Heuristic.SSTF) {
                fn = (pending, head, dir) -> hs.sstf(pending, head);
            } else if (h == Heuristic.LOOK) {
                fn = (pending, head, dir) -> {
                    //loook needs more care than the others because it cares about direction so much
                    Request r = hs.look(pending, head, dir < 0);
                    if (r != null) {
                        return r;
                    } else {
                        return hs.look(pending, head, dir > 0);
                    }
                };
            } else if (h == Heuristic.C_LOOK) {
                // always sweeps left; at the far left, the simulator springs the head to the max track
                fn = (pending, head, dir) -> hs.cLook(pending, head);
            } else {
                fn = (pending, head, dir) -> hs.optimal(pending, head);
            }
            List<Request> input = reqs;
            if (h == Heuristic.OPTIMAL) {
                // for optimal all the request sare at the front so this fixes what would look like weird arrival times
                input = new ArrayList<>();
                for (Request q : reqs){
                    input.add(new Request(0, q.track()));
                }
            }
            SimResult r = Simulator.run(input, fn, startTrack, timePerTrack, trace, h.name());            
            System.out.println(h + " totalSeek=" + r.totalSeek() + " avgWait=" + r.avgWait()+ " maxWait=" + r.maxWait()+ " endTime=" + r.endTime());
            if (csv != null) {
                csv.println(h + "," + g + "," + l + "," + minCluster + "," + maxCluster + "," + spread + "," + gapIn + "," + gapOut + "," + timePerTrack + "," + startTrack + "," + n +"," + seed + "," + r.totalSeek() + "," + r.avgWait() + "," + r.maxWait() + "," + r.endTime());
            }
        }
        if (csv != null) csv.close();
        if (trace != null) trace.close();
    }
}