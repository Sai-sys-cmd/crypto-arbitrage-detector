# Crypto Arbitrage Detector

The same coin often has a slightly different price on two exchanges. If BTC is $100.00 on Coinbase and $100.05 on Kraken, you could buy on one, sell on the other and keep 5 cents. This project finds those gaps live, predicts which ones will still be there by the time an order arrives, and tests every one of them with paper trading.

- Streams 30 pairs from Coinbase and Kraken and keeps 60 live order books
- Finds loops of trades that end with more money than they started with, using Bellman-Ford
- Waits 300 ms, then prices every loop again to see if the gap was still there
- Uses a LightGBM model to guess which gaps will last
- Shows everything on a live dashboard

It only does paper trading, with no API keys, accounts or real orders. The gaps are real, but a normal account's fees are bigger than almost all of them, so I also measured [what it would take](#fees).

**[See it live](https://arbgraph.onrender.com)**. It runs on a small free server, so the speed it shows isn't the same as the numbers below, which are from my laptop. If the server is down, the page plays 5 minutes of real prices that I recorded.

![The dashboard with loops that lasted in gold and ones that did not in red](docs/dashboard.png)

Each dot is a currency on an exchange, Kraken on the left and Coinbase on the right. Each line is a pair you can trade, or the same coin on both exchanges. A line flashes when its price changes. When a loop is found its path lights up, gold if the gap lasted and red if it didn't.

## Results

I recorded both exchanges from Dec 27 to Jan 1, a bit over 4 days, and replayed all of it through the detector. The model was trained on the older days and tested on the last 24 hours, which it never saw.

| On the test day (120,196 loops) | Still there after 300 ms (precision) | Recall | PR-AUC |
|---|---|---|---|
| Take every loop | 62.2% | 100% | 0.622 |
| Only take the bigger gaps | 70.5% | 66.8% | 0.755 |
| **Only take what the model picks** | **76.1%** | 79.5% | 0.861 |
| Only the model's best picks | 90.7% | 39.9% | 0.861 |

Its picks last 76.1% of the time, against 62.2% without it. For the loops it's most sure about, it's 90.7%. The scores mean what they say, too: of the loops it gave an 80 to 90% chance, 89.4% lasted.

| | |
|---|---|
| Live updates | 1,364 per second |
| From price update to loop found | 24 ms median, 44 ms p99 |
| Replaying recordings | 105,364 per second |

The live numbers are from a 10 minute run on Jan 1 on my laptop, with nothing else running. They show how fast the market moves, and the replay shows how much the engine can handle. Most of the 24 ms is waiting for the next check.

### Fees

Everything above is before fees. To see what it would take to really trade this, I priced every loop with three different fees:

| Average per $1,000 loop, after 300 ms | Every loop | Model's best picks |
|---|---|---|
| No fees | +$0.03 | +$0.22 |
| Fees of the biggest traders | -$0.99 | -$0.81 |
| Fees of a new account | -$26.38 | -$27.26 |

I also priced them after different delays, to see if the problem is the fees or the speed. It's the fees. The model's best picks break even at 0.0058% per trade, and with no delay at all it's 0.0068%. Kraken's lowest fee on normal pairs is 0.05%, for people who trade $500 million a month. Out of 486,825 loops, 4 made money with a new account's fees, all of them TAO, and at least one of those [couldn't really be traded](#problems-along-the-way).

![Gaps left after each delay, and the fee needed to break even](docs/fees-and-speed.png)

### Where the numbers come from

| Numbers | Command |
|---|---|
| Loops, replay speed | `scripts/replay.sh 2027-01-01T05:50:00Z` |
| Model and baselines | `cd model && .venv/bin/python -m arbitrage_model.train` |
| Fees, delays and the chart | `cd model && .venv/bin/python -m arbitrage_model.study ../docs/fees-and-speed.png` |
| Live speed | `scripts/measure.sh 10` |

The recordings are 23 GB, so they're not in the repo. If you record your own days you'll get different numbers.

## How it works

```mermaid
flowchart LR
    K[Kraken] --> B[Order books]
    C[Coinbase] --> B
    B --> G[Trade graph]
    G --> D[Bellman-Ford]
    D --> P[Paper trade<br>after 300 ms]
    D --> M[LightGBM score]
    M --> P
    P --> DB[(Postgres)]
    P --> W[Dashboard]
```

**Order books.** Each exchange sends the full book once and then only the changes. Kraken also sends a checksum with every message, so I can tell if my copy is wrong. If it is, or if the connection drops, the book gets emptied and loaded again. An empty book is safer than an old one, because the detector can't trade on it.

**The graph.** Every currency on every exchange is a node, like BTC on Kraken. Every possible trade is an edge. The price of a trade isn't just the best price. It's the average you'd get for $1,000, going through the book level by level.

**Finding loops.** Say a loop has three trades with rates 0.5, 4 and 0.501. Multiply them and you get 1.002, so $1,000 turns into $1,002. Bellman-Ford finds loops that add up to less than zero, not loops that multiply to more than one. Taking the negative log of each rate turns one problem into the other, so a profitable loop becomes a negative cycle. It checks every 20 ms if a price changed.

**The model.** For each loop it looks at 12 numbers, like the size of the gap, how much the prices moved in the last second or two, and how much money is at the best price. It answers with the chance that the gap is still there after 300 ms.

**Engine and model are separate.** The engine is Java with Spring Boot. The model is a small Python service, so the same Python code makes the inputs for training and for live loops. The engine never waits for it. If a score isn't back in 300 ms it's left empty.

## Run it

You need Docker.

```
docker compose up -d --build
```

Then open http://localhost:3000. It uses live prices, so you should see loops within a few seconds. `docker compose down` stops it.

<details>
<summary>Running it without Docker, and recording your own data</summary>

You need Java 21, Python 3.11, Node 26 and Docker for the database. The scripts are made for macOS. LightGBM on a Mac also needs `brew install libomp`.

```
cd model
python3.11 -m venv .venv
.venv/bin/pip install -e ".[dev]"
cd ..
scripts/dev.sh
```

The page is on http://localhost:5173. To get your own numbers:

```
scripts/record.sh start      # from Terminal, not VS Code. about 6 GB a day
docker compose up -d postgres
scripts/replay.sh            # about 30 minutes for each recorded day
```

Then run the commands from the table above.

Tests:

```
cd engine && ./gradlew build
cd model && .venv/bin/ruff check && .venv/bin/pytest
cd dashboard && npm ci && npm run lint && npm test && npm run build
```

To record a new backup for the demo, run `scripts/dev.sh` and then `npm run record-demo` in `dashboard`. `scripts/deploy.sh` updates the live server, which only works with my key.

</details>

## How I built it

**Order book.** I started with one exchange and one book. Prices are `BigDecimal`, because doubles aren't exact and the checksum needs every digit. Kraken doesn't tell you when a price falls out of its top levels, so old ones pile up and the checksum stops matching until you trim them yourself. I also made the book thread safe. Without that, the detector can read a new bid next to an old ask, which looks like free money that was never there.

**Second exchange and recorder.** Coinbase works differently: no checksum, but numbered messages, so a skipped number means one got lost. I picked the 30 pairs that trade the most on both exchanges. Then I wrote every raw message to disk and left that running, because the model would need days of data.

**Graph and Bellman-Ford.** This is where I saw that the fees are far bigger than almost every gap. If I only looked for loops that are profitable after fees, I'd find almost nothing and have nothing to train on. So I changed the plan: find gaps before fees, predict which ones last, and save the result after fees next to it.

**Paper trading and replay.** Loops get saved to Postgres with what they were worth after the delay. Replay runs the recordings through the same code as live, with the recorded time as the clock, so I can change something and test it on the same days again. The first version was too slow. A profiler showed most of the time was Bellman-Ford looking up nodes in a map, so I numbered the nodes and used arrays.

**The model.** I split the data by time and never randomly. Loops a few seconds apart are almost the same, so a random split would let the model see the answers. There's a test that fails if a test loop is older than a training loop. The cutoffs come from the 12 hours before the test day, not from the test day itself.

**Dashboard and Docker.** The graph is drawn on a canvas without a graph library. After that I put everything in Docker and had GitHub run all the tests on every push.

**Fees and speed.** At the end I still didn't know if the problem was the fees or the delay, so I tested both. It's the fees.

**Live demo.** I wanted a link that people can just open. The first version only played a recording in the browser. Then I put the engine and model on a free Azure student server, with Postgres on a second one. It only has 1 GB of memory, so I had to give Java a lot less. Being public also meant closing a hole: anyone connected could have sent fake loops to every open dashboard.

Built with the assistance of Claude Code.

## Problems along the way

- **Fake profits.** Three TAO loops looked profitable in one day, even after fees. I checked the price history, and Coinbase had no TAO trades for about 10 hours that day, so at least one of them was against a price nobody could trade at. The engine doesn't know when an exchange pauses a coin.
- **The recorder kept dying.** Every time I quit VS Code, the recorder stopped. I fixed it twice for the wrong reason before I read the macOS log. macOS was stopping everything VS Code had started. Starting it from Terminal works.
- **Coinbase refused my subscription.** I started with 40 pairs, but it only allows 30 books per connection. The app also stayed connected with empty books and didn't notice. Now a refusal counts as a failed connection.
- **Standing gaps.** Some gaps stay open for a long time and got logged over and over. Now a loop has to be gone for 5 seconds before it counts as new.

<details>
<summary>Limitations</summary>

- It's only about 4 days of data, and the test day was New Year's Eve. Gaps lasted longer than on the days before, so a normal day could look worse.
- The cutoff for the "best picks" took 10% of the loops on the 12 hours before the test day, but 27% on the test day itself.
- It assumes you already have coins on both exchanges, that all trades in a loop go in at the same time, and that your orders don't move the price.
- Bellman-Ford gives one loop at a time, not always the best one. Loops that share a trade with one that was already found get missed.
- Coinbase blocks scripts from its fee page, so its fees come from other sites and they don't all agree. I couldn't find its stablecoin fee, so those pairs pay the normal one.
- There are some short holes in the recordings from wifi drops and the laptop sleeping. Loops that ran into one are left out.

</details>

## What's next

- Keep recording, and test on a whole week instead of one day
- Detect when an exchange pauses a coin
- Try limit orders, which have lower fees but might not get filled
