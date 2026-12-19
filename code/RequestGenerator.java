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
    double[] baseWeights(GlobalSpread g) {
        double[] w = new double[TRACKS];
        double mid = (TRACKS - 1) / 2.0;
        double sigma = (TRACKS - 1) / 6.0;
        for (int i = 0; i < TRACKS; i++) {
            double x = (i + 0.5) / TRACKS; // 0-1, never exactly 0 or 1
            double bell = Math.exp(-Math.pow(i - mid, 2) / (2 * sigma * sigma)); //had to google how bell curves work exaclty
            if (g == GlobalSpread.UNIFORM) {
                w[i] = 1.0;
            } else if (g == GlobalSpread.BELL) {
                w[i] = bell;
            } else if (g == GlobalSpread.REVERSE_BELL) {
                w[i] = 1.0 - bell + 0.01;          // I tested it without the 0.01 and it made the middle impossible
            } else if (g == GlobalSpread.RIGHT_SKEW) {
                w[i] = x * Math.pow(1 - x, 4);     // right skew
            } else {
                w[i] = Math.pow(x, 4) * (1 - x);   // left skew
            }
        }
        return w;
    }
    // the local weights is basically when you're in a cluster, you increase the weights around where the cluster started
    // of course if it's reverse clustered you decrease the weights for around when the cluster started.
    double[] localWeights(double[] base, LocalSpread local, int prev, double spread) {
        double[] w = new double[TRACKS];
        for (int i = 0; i < TRACKS; i++) {
            int d = Math.abs(i - prev);
            double factor;
            if (local == LocalSpread.RANDOM) {
                factor = 1.0;
            } else if (local == LocalSpread.CLUSTERED) {
                factor = Math.exp(-d / spread);        // clustered
            } else {
                factor = 1.0 - Math.exp(-d / spread);  // reverse clustered
            }
            w[i] = base[i] * factor;
        }
        return w;
    }

    //this is how we actually pick where the random request shows up for the track
    //for time in and out we do that in main
    int sample(double[] weights) {
        double total = 0;
        for (double v : weights) total += v;
        double r = rng.nextDouble() * total;
        for (int i = 0; i < weights.length; i++) {
            r -= weights[i];
            if (r < 0) return i;
        }
        return weights.length - 1;  // safety for rounding floating point numbers
    }

    
    double expGap(double mean) { 
        return -mean * Math.log(1 - rng.nextDouble());
    }

    //n: how many requests, g: global spread type (uniform, bell, etc.), l: localspread(clustering)
    //max/minclusteres is the range for how big clusters can be, if you want a fixed cluster size set them to be the same
    //spread is how large the clusters are
    //gapInCluster is for time between requests in a cluster, gapBetween is for between clusters.
    List<Request> generate(int n, GlobalSpread g, LocalSpread l,
                           int minCluster, int maxCluster, double spread,
                           double gapInCluster, double gapBetweenClusters) {
        double[] base = baseWeights(g);
        List<Request> out = new ArrayList<>();
        int prev = -1; //for clustering
        int remaining = 0;
        double t = 0; //time

        while (out.size() < n) {
            boolean newCluster = (remaining == 0);
            if (newCluster) {
                remaining = minCluster + rng.nextInt(maxCluster - minCluster + 1);
                prev = -1;  // first request of a cluster uses only the global spread
            }
            double[] weights;
            if (prev < 0){
                weights = base;
            } else {
                weights = localWeights(base, l, prev, spread);
            }
            int track = sample(weights);

            // advance the clock
            if (newCluster) {
                t += expGap(gapBetweenClusters);
            } else {
                t += expGap(gapInCluster);
            }
            out.add(new Request(t, track));

            prev = track;
            remaining--;
        }
        return out;
    }
    
}