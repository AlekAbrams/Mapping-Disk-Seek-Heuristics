import pandas as pd
import plotly.express as px

data = pd.read_csv("data/results.csv")

metrics = ["total_seek", "avg_wait", "max_wait", "end_time"]
avg = data.groupby(["global", "heuristic"])[metrics].mean().reset_index()
avg = avg[avg["heuristic"].isin(["SSTF","LOOK","C_LOOK","OPTIMAL"])]

long = avg.melt(id_vars=["global", "heuristic"], var_name="metric", value_name="average")

fig = px.bar(long, x="global", y="average", color="heuristic", barmode="group", facet_col="metric", facet_col_wrap=2)
fig.update_yaxes(matches=None, showticklabels=True)

fig.show()
