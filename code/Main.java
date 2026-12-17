// Simulates the heuristics from disk seek when given a heuristic and a list of requests.
//main

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Which disk-scheduling heuristic to run.
// OPTIMAL is an offline baseline: every request is treated as pending at t=0.
enum Heuristic { FCFS, SSTF, LOOK, C_LOOK, OPTIMAL }

// The shape every heuristic method must have:
// given the requests that have arrived, the head position and direction,
// return the request to move toward next.
@FunctionalInterface
interface HeuristicFn {
    Request next(List<Request> pending, double head, int direction);
}

// What one simulation run reports.
record SimResult(double totalSeek, double avgWait, double maxWait, double endTime) {}

// Event-driven simulation: re-runs the heuristic every time a request
// arrives or a request is completed.
class Simulator {
    //method for logging information to a trace for the csv later
    static void log(PrintWriter trace, String label, String kind, double time, double track) {
        if (trace != null) {
            trace.println(label + "," + kind + "," + time + "," + track);
        }    
    }
    
    static SimResult run(List<Request> all, HeuristicFn fn, int startTrack, double timePerTrack, PrintWriter trace, String label) {
        List<Request> pending = new ArrayList<>();
        int nextArrival = 0; // index of the next request not yet "made"
        double t = 0;
        double head = startTrack;
        double totalSeek = 0;
        double totalWait = 0;
        double maxWait = 0;
        int dir = 1;
        int done = 0;

        //logs arrivals and initials for the animation
        log(trace, label, "head", 0, head);
        for (Request r : all){
            log(trace, label, "arrive", r.time(), r.track());
        }

        while (done < all.size()) {
            // Add every request whose time has come
            while (nextArrival < all.size() && all.get(nextArrival).time() <= t) {
                pending.add(all.get(nextArrival));
                nextArrival++;
            }

            // Nothing to do: skip ahead to the next arrival
            if (pending.isEmpty()) {
                t = all.get(nextArrival).time();
                log(trace, label, "head", t, head);
                continue;
            }

            // Ask the heuristic where to go
            Request target = fn.next(pending, head, dir);
            if (target == null) {
                // C-LOOK spring return: head snaps to the highest possible track.
                // The spring is imprecise, so it costs no seek distance or time.
                head = RequestGenerator.TRACKS - 1;
                target = fn.next(pending, head, dir);
            }
            double dist = Math.abs(target.track() - head);
            if (target.track() > head) {
                dir = 1;
            } else if (target.track() < head) {
                dir = -1;
            }
            double reachTime = t + dist * timePerTrack;

            double nextArrivalTime;
            if (nextArrival < all.size()) {
                nextArrivalTime = all.get(nextArrival).time();
            } else {
                nextArrivalTime = Double.POSITIVE_INFINITY;
            }

            if (nextArrivalTime < reachTime) {
                // A new request shows up mid-move: move partway, then re-run the heuristic
                double moved = (nextArrivalTime - t) / timePerTrack;
                head += dir * moved;
                totalSeek += moved;
                t = nextArrivalTime;

                //logs arm movement
                log(trace, label, "head", t, head);

            } else {
                // Reached the target: complete it
                head = target.track();
                totalSeek += dist;
                t = reachTime;

                //logs arm movement
                log(trace, label, "head", t, head);
                log(trace, label, "served", t, head);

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
    public static void main(String[] args) {
        // Turn key-value pairs into a map
        Map<String, String> opts = new HashMap<>();
        for (String a : args) {
            String[] kv = a.split("=", 2);
            if (kv.length != 2) {
                System.err.println("Bad argument: " + a + "  (expected key=value)");
                printUsage();
                System.exit(1);
            }
            opts.put(kv[0].toLowerCase(), kv[1]);
        }

        // Reads each setting, default is totally random if it's missing
        // Reads based on key-value pairs so position doesn't matter in the arg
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
        // example: cluster=3-8 is a range; cluster=5 is a single size
        String[] c = opts.getOrDefault("cluster", "1").split("-");
        int minCluster = Integer.parseInt(c[0]);
        int maxCluster = Integer.parseInt(c[c.length - 1]);

        // Which heuristics to run: one, or heuristic=all for every one
        List<Heuristic> toRun = new ArrayList<>();
        if (heuristicArg.equals("ALL")) {
            toRun.addAll(List.of(Heuristic.values()));
        } else {
            toRun.add(Heuristic.valueOf(heuristicArg));
        }

        // Generate the requests (only generates once, each heuristic iterates over the same list)
        // This ensures fairness, there's no point in comparing if we're using different lists
        RequestGenerator gen = new RequestGenerator(seed);
        List<Request> reqs = gen.generate(n, g, l, minCluster, maxCluster, spread, gapIn, gapOut);

        System.out.printf("global=%s local=%s cluster=%d-%d spread=%.1f gapin=%.2f gapout=%.2f n=%d seed=%d%n",
                g, l, minCluster, maxCluster, spread, gapIn, gapOut, n, seed);

        // Optional CSV output: rows are appended, header written only if the file is new/empty
        PrintWriter csv = null;
        String csvPath = opts.get("csv");
        if (csvPath != null) {
            try {
                Path p = Path.of(csvPath);
                boolean fresh = !Files.exists(p) || Files.size(p) == 0;
                csv = new PrintWriter(new FileWriter(csvPath, true));
                if (fresh) {
                    csv.println("heuristic,global,local,cluster_min,cluster_max,spread,gapin,gapout,timepertrack,start,n,seed,total_seek,avg_wait,max_wait,end_time");
                }
            } catch (IOException e) {
                System.err.println("Could not open csv file: " + e.getMessage());
                System.exit(1);
            }
        }

        //Creates trace that will keep track of the animation via the logs
        PrintWriter trace = null;
        String tracePath = opts.get("trace");
        if (tracePath != null) {
            try {
                trace = new PrintWriter(new FileWriter(tracePath));
                trace.println("heuristic,kind,time,track");
            } catch (IOException e) {
                System.err.println("Could not open trace file: " + e.getMessage());
                System.exit(1);
            }
        }

        // Run all the heuristics that were assigned
        for (Heuristic h : toRun) {
            Heuristics hs = new Heuristics();
            HeuristicFn fn = switch (h) {
                case FCFS    -> (pending, head, dir) -> hs.fcfs(pending);
                case SSTF    -> (pending, head, dir) -> hs.sstf(pending, head);
                case LOOK    -> (pending, head, dir) -> {
                    // keep sweeping in the current direction; reverse when nothing is left that way
                    Request r = hs.look(pending, head, dir < 0);
                    return r != null ? r : hs.look(pending, head, dir > 0);
                };
                // always sweeps left; at the far left, the simulator springs the head to the max track
                case C_LOOK  -> (pending, head, dir) -> hs.cLook(pending, head);
                case OPTIMAL -> (pending, head, dir) -> hs.optimal(pending, head);
            };
            List<Request> input = reqs;
            if (h == Heuristic.OPTIMAL) {
                // optimal assumes all requests are pending up front, so drop arrival times
                input = new ArrayList<>();
                for (Request q : reqs) input.add(new Request(0, q.track()));
            }
            SimResult r = Simulator.run(input, fn, startTrack, timePerTrack, trace, h.name());            
            System.out.printf("%-7s totalSeek=%10.1f  avgWait=%8.2f  maxWait=%8.2f  endTime=%10.2f%n",
                    h, r.totalSeek(), r.avgWait(), r.maxWait(), r.endTime());
            if (csv != null) {
                csv.printf(java.util.Locale.ROOT, "%s,%s,%s,%d,%d,%s,%s,%s,%s,%d,%d,%d,%s,%s,%s,%s%n",
                        h, g, l, minCluster, maxCluster, spread, gapIn, gapOut, timePerTrack, startTrack, n, seed,
                        r.totalSeek(), r.avgWait(), r.maxWait(), r.endTime());
            }
        }
        if (csv != null) csv.close();
        if (trace != null) trace.close();
    }

    static void printUsage() {
        System.err.println("""
            Usage: java Main key=value ...
              heuristic=    fcfs | sstf | look | c_look | optimal | all          (default fcfs)
              global=       uniform | bell | reverse_bell | left_skew | right_skew (default uniform)
              local=        random | clustered | reverse_clustered              (default random)
              cluster=      cluster size, e.g. 5 or 3-8                          (default 1)
              spread=       how tight clusters are, smaller = tighter            (default 5)
              gapin=        mean time between requests inside a cluster          (default 1)
              gapout=       mean time between clusters                           (default 1)
              timepertrack= time for the head to move one track                  (default 1)
              n=            number of requests                                   (default 1000)
              start=        starting head track                                  (default 50)
              seed=         random seed                                          (default 42)
              csv=          file to append results to (header added if new)
            """);
    }
}