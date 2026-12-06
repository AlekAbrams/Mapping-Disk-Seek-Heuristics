// Takes a spread type and generates a random request list from it

// choose spread type

//3 categories of request modification:

// 1. global spread
// - completely random
// - bell
// - reverse bell
// - left skewed
// - right skewed

// 2. local spread
// - completely random
// - clustered, cluster size n-m (a request in a cluster is more likely to be closer to the previous request)
// - Reverse clustered, size n-m (each request is more likely to be farther away from the previous request)

// 3. arrival rate
// - completely random
// - pause length
// - time clustered

// generate random request list from spread type

import java.util.*;

record Request(double time, int track) {}

enum GlobalSpread { UNIFORM, BELL, REVERSE_BELL, LEFT_SKEW, RIGHT_SKEW }
enum LocalSpread  { RANDOM, CLUSTERED, REVERSE_CLUSTERED }

class RequestGenerator {
    static final int TRACKS = 100;
    private final Random rng;

    RequestGenerator(long seed) {
        rng = new Random(seed);
    }
    //makes an array of weights: higher number means more likely, lower number means less likely
    //This part not random
    double[] baseweights(GlobalSpread g) {
        double[] w = new double[TRACKS];
        double mid = (TRACKS-1)/2;
        double sigma = (TRACKS-1)/6;
        for (int i = 0; i < TRACKS; i++) {
            double x = (i + 0.5) / TRACKS; // 0-1, never exactly 0 or 1
            double bell = Math.exp(-Math.pow(i - mid, 2) / (2 * sigma * sigma));
            w[i] = switch (g) {
                case UNIFORM      -> 1.0;
                case BELL         -> bell;
                case REVERSE_BELL -> 1.0 - bell + 0.01;          // small floor so the middle isn't impossible
                case RIGHT_SKEW   -> x * Math.pow(1 - x, 4);     // peak near low tracks, long tail to the right
                case LEFT_SKEW    -> Math.pow(x, 4) * (1 - x);   // peak near high tracks, long tail to the left
            };
        }
        return w;
    }
    
    double[] localWeights(double[] base, LocalSpread l, int prev, double spread) {
        double[] w = new double[TRACKS];
        for (int i = 0; i < TRACKS; i++) {
            int d = Math.abs(i - prev);
            double factor = switch (l) {
                case RANDOM            -> 1.0;
                case CLUSTERED         -> Math.exp(-d / spread);        // closer = more likely
                case REVERSE_CLUSTERED -> 1.0 - Math.exp(-d / spread);  // farther = more likely
            };
            w[i] = base[i] * factor;
        }
        return w;
    }


    int sample(double[] w) {
        double total = 0;
        for (double v : w) total += v;
        double r = rng.nextDouble() * total;
        for (int i = 0; i < w.length; i++) {
            r -= w[i];
            if (r < 0) return i;
        }
        return w.length - 1;  // floating-point rounding safety
    }

    
    double expGap(double mean) { 
        return -mean * Math.log(1 - rng.nextDouble());
    }


        List<Request> generate(int n, GlobalSpread g, LocalSpread l,
                           int minCluster, int maxCluster, double spread,
                           double gapInCluster, double gapBetweenClusters) {
        double[] base = baseWeights(g);
        List<Request> out = new ArrayList<>();
        int prev = -1;
        int remaining = 0;
        double t = 0;

        while (out.size() < n) {
            boolean newCluster = (remaining == 0);
            if (newCluster) {
                remaining = minCluster + rng.nextInt(maxCluster - minCluster + 1);
                prev = -1;  // first request of a cluster uses only the global spread
            }
            double[] w;
            if (prev < 0){
                w = base;
            } else {
                w =localWeights(base, l, prev, spread);
            }
            int track = sample(w);

            if (newCluster){
                expGap(gapBetweenClusters);
            } else {
                expGap(gapInCluster);
            }
            out.add(new Request(t, track));

            prev = track;
            remaining--;
        }
        return out;
    }
    
}