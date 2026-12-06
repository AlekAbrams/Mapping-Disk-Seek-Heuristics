import pandas as pd
import plotly.express as px

data = pd.read_csv("data/results.csv")

fcfs = data[data["heuristic"] == "FCFS"]

params = ["cluster_min", "cluster_max", "spread", "gapin", "gapout"]
metrics = ["total_seek", "avg_wait", "max_wait", "end_time"]

avg = fcfs.groupby(params)[metrics].mean().reset_index()

avg["group"] = ["A", "B", "C", "D"]
avg["setting"] = [
    "Cluster 1, spread 5, gapin 1, gapout 1",
    "Cluster 3-8, spread 5, gapin 0.5, gapout 5",
    "Cluster 5, spread 3, gapin 0.2, gapout 10",
    "Cluster 10-20, spread 2, gapin 0.5, gapout 20",
]

long = avg.melt(id_vars=["group", "setting"], value_vars=metrics, var_name="metric", value_name="average")

fig = px.bar(
    long,
    x="group",
    y="average",
    color="setting",
    facet_col="metric",
    facet_col_wrap=2,
    category_orders={"metric": metrics},
    labels={"group": "Setting", "average": "Average"},
)
fig.update_yaxes(matches=None, showticklabels=True)

fig.show()