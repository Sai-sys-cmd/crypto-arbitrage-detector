"""Print the pairs that trade the most on both Kraken and Coinbase.

Usage: python3.11 scripts/choose_pairs.py [count]
"""

import json
import sys
import urllib.request
from dataclasses import dataclass

KRAKEN_API = "https://api.kraken.com/0/public"
COINBASE_PRODUCTS = (
    "https://api.coinbase.com/api/v3/brokerage/market/products?product_type=SPOT"
)

# Kraken's REST API still uses its own names for these two.
KRAKEN_NAMES = {"XBT": "BTC", "XDG": "DOGE"}

# The same ticker can mean different coins on each exchange. Prices this far apart
# are treated as a different coin, not as an opportunity.
MAX_PRICE_DIFFERENCE = 0.02

# Coinbase refuses a connection that asks for more than 30 order books.
DEFAULT_COUNT = 30


@dataclass(frozen=True)
class Market:
    price: float
    quote_volume: float


@dataclass(frozen=True)
class Candidate:
    symbol: str
    kraken_usd: float
    coinbase_usd: float

    @property
    def smaller_volume(self) -> float:
        return min(self.kraken_usd, self.coinbase_usd)


def fetch(url: str) -> dict:
    request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(request, timeout=20) as response:
        return json.load(response)


def kraken_markets() -> dict[str, Market]:
    pairs = fetch(f"{KRAKEN_API}/AssetPairs")["result"]
    tickers = fetch(f"{KRAKEN_API}/Ticker")["result"]
    markets = {}
    for key, pair in pairs.items():
        if pair["status"] != "online" or "wsname" not in pair or key not in tickers:
            continue
        base, quote = (KRAKEN_NAMES.get(n, n) for n in pair["wsname"].split("/"))
        volume, average_price = tickers[key]["v"][1], tickers[key]["p"][1]
        markets[f"{base}/{quote}"] = Market(
            price=float(tickers[key]["c"][0]),
            quote_volume=float(volume) * float(average_price),
        )
    return markets


def coinbase_markets() -> dict[str, Market]:
    markets = {}
    for product in fetch(COINBASE_PRODUCTS)["products"]:
        # An alias such as BTC-USDC shows the same book as BTC-USD.
        if product["status"] != "online" or product["trading_disabled"]:
            continue
        if product["alias"] or not product["price"]:
            continue
        markets[product["product_id"].replace("-", "/")] = Market(
            price=float(product["price"]),
            quote_volume=float(product["approximate_quote_24h_volume"] or 0),
        )
    return markets


def usd_price(currency: str, kraken: dict[str, Market]) -> float | None:
    if currency == "USD":
        return 1.0
    market = kraken.get(f"{currency}/USD")
    return market.price if market else None


def candidates(
    kraken: dict[str, Market], coinbase: dict[str, Market]
) -> list[Candidate]:
    found = []
    for symbol in kraken.keys() & coinbase.keys():
        on_kraken, on_coinbase = kraken[symbol], coinbase[symbol]
        rate = usd_price(symbol.split("/")[1], kraken)
        if rate is None:
            continue
        if abs(on_kraken.price / on_coinbase.price - 1) > MAX_PRICE_DIFFERENCE:
            continue
        found.append(
            Candidate(
                symbol, on_kraken.quote_volume * rate, on_coinbase.quote_volume * rate
            )
        )
    return sorted(found, key=lambda c: c.smaller_volume, reverse=True)


def main() -> None:
    count = int(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_COUNT
    print(f"{'pair':<12}{'kraken 24h':>16}{'coinbase 24h':>16}")
    for pair in candidates(kraken_markets(), coinbase_markets())[:count]:
        print(f"{pair.symbol:<12}{pair.kraken_usd:>16,.0f}{pair.coinbase_usd:>16,.0f}")


if __name__ == "__main__":
    main()
