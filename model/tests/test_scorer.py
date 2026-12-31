import pytest
from fastapi.testclient import TestClient

from arbitrage_model.scorer import app

client = TestClient(app)


def trade(**changes) -> dict:
    return {
        "exchange": "kraken",
        "best_level_usd": 5000.0,
        "depth_usd": 90000.0,
        "imbalance": 0.5,
        "spread": 0.0001,
        "volatility": 0.0001,
        "price_age_ms": 200,
        "recent_move": 0.0,
    } | changes


def score(gap: float, *trades: dict) -> float:
    response = client.post(
        "/score", json={"profit_before_fees": gap, "trades": list(trades)}
    )

    assert response.status_code == 200

    return response.json()["score"]


def test_gives_a_bigger_gap_a_better_chance():
    small = score(0.00001, trade(), trade(exchange="coinbase"))
    big = score(0.001, trade(), trade(exchange="coinbase"))

    assert 0 < small < big < 1


def test_order_of_the_trades_does_not_matter():
    kraken, coinbase = trade(), trade(exchange="coinbase", spread=0.0004)

    assert score(0.0001, kraken, coinbase) == score(0.0001, coinbase, kraken)


def test_works_before_there_is_any_volatility():
    assert 0 < score(0.0001, trade(volatility=None), trade(volatility=None)) < 1


@pytest.mark.parametrize("trades", [[], [{"exchange": "kraken"}]])
def test_refuses_a_loop_with_missing_data(trades):
    response = client.post("/score", json={"profit_before_fees": 0.1, "trades": trades})

    assert response.status_code == 422
