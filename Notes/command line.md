For the animation:
Make sure to have all stuff installed 

java Main heuristic=all n=100 trace=trace.csv
py trace_animate.py trace.csv


For results.csv: 
several commands with different parameters all appended. 
java Main heuristic=all global=uniform local=random cluster=1 spread=5 gapin=1 gapout=1 n=1000 seed=1 csv=results.csv