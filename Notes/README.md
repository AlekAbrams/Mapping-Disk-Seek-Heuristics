How to create a results.csv file
We already have one created that was used in our presentation. Ideally don't change this one as it might mess with our graphs (It shouldn't)

Creating a results file took running several command lines and appending them to a csv. Any terms labled as "X" followed by a maximum recomendation in parenthesis you can edit to any positive integer. Otherwise pick an option within the parenthesis. All of these options create a specific run of a heuristic solving a set of requests. 
Global: global spread of clusters
Local: local spread of clusters
cluster: number of requests in cluster
spread: how many tracks a cluster covers
gapin: time between requests in a cluster
gapout: time between requests between clusters
n: number of requests
seed: the random seed.

java Main heuristic=all global=(uniform, bell, reverse_bell, skewed_right, skewed_left) local=(random, clustered, reverse, clustered) cluster=X(20) spread=X(10) gapin=X(1; can be decimal) gapout=X(10; can be decimal) n=X(number of requests) seed=X csv=DavidResults.csv

How to run the animation
Make sure to have py and plotly installed.

First you must make a trace file. This is not required and any trace you make will look similarly to ours. N can be any number 0-infinity technincally, thought I'd strongly reccomend staying at 100 as thats all thats really necessary.
java Main heuristic=all n=100 trace=trace.csv

Then run the animation. This should open in your browser and should run without issues but I tested it on chrome.
py trace_animate.py trace.csv

How to generate the graphs
If you want to generate our graphs that we used in our presentation you can go to any pything file with the name slideX and run it in whatever editor you use. This should open up a tab on your browser with the graphs. 

