import pandas as pd
import plotly.express as px

data = pd.read_csv("data/results.csv")

uniform = data[data["global"] == "REVERSE_BELL"]
uniform = uniform[uniform["heuristic"].isin(["SSTF","LOOK","C_LOOK","OPTIMAL"])]

metrics = ["avg_wait", "max_wait"]

avg = uniform.groupby(["local", "heuristic"])[metrics].mean().reset_index()

long = avg.melt(id_vars=["local", "heuristic"], value_vars=metrics, var_name="metric", value_name="average")

fig = px.bar(
    long,
    x="local",
    y="average",
    color="heuristic",
    barmode="group",
    facet_col="metric",
    category_orders={
        "metric": metrics,
        "heuristic": ["FCFS", "SSTF", "LOOK", "C_LOOK", "OPTIMAL"],
        "local": ["RANDOM", "CLUSTERED", "REVERSE_CLUSTERED"],
    },
    labels={"local": "Local spread", "average": "Average"},
)

fig.update_yaxes(matches=None, showticklabels=True)

fig.show()