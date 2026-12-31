"""Scores new loops for the engine.

Usage: uvicorn arbitrage_model.scorer:app
"""

import lightgbm as lgb
import pandas as pd
from fastapi import FastAPI
from pydantic import BaseModel, Field

from arbitrage_model import features
from arbitrage_model.train import CUTOFF, MODEL, score

app = FastAPI()
model = lgb.Booster(model_file=MODEL)
cutoff = float(CUTOFF.read_text())


class Trade(BaseModel):
    exchange: str
    best_level_usd: float
    depth_usd: float
    imbalance: float
    spread: float
    volatility: float | None
    price_age_ms: int
    recent_move: float


class Loop(BaseModel):
    profit_before_fees: float
    trades: list[Trade] = Field(min_length=1)


class Score(BaseModel):
    score: float
    approved: bool


@app.post("/score")
def score_loop(loop: Loop) -> Score:
    loops = pd.DataFrame({"profit_before_fees": [loop.profit_before_fees]})
    trades = pd.DataFrame([trade.model_dump() for trade in loop.trades])

    # otherwise it isn't a number column when every trade is missing it
    trades["volatility"] = trades["volatility"].astype(float)

    # same code as training, so both see the same numbers
    inputs = features.build(loops, trades.assign(loop_id=0))

    chance = score(model, inputs)[0]

    return Score(score=chance, approved=chance >= cutoff)
