import sys
import numpy as np
import pandas as pd
import plotly.express as px

data = pd.read_csv(sys.argv[1] if len(sys.argv) > 1 else "trace.csv")
#filters data to sort rows chronologically
head = data[data["kind"] == "head"].sort_values("time")

rows = []
#turns the data into animation points
for h, data in head.groupby("heuristic"):
    for time in np.linspace(0, head["time"].max(), 100):
        rows.append({"heuristic": h, "time": round(time, 1), "track": np.interp(time, data["time"], data["track"]), "y": 0})

#animates
fig = px.scatter(pd.DataFrame(rows), x="track", y="y", facet_row="heuristic",animation_frame="time", range_x=[0, 100], range_y=[-1, 1])
fig.update_traces(marker=dict(size=20, symbol="square"))
fig.update_yaxes(showticklabels=False, title_text="")
fig.show()