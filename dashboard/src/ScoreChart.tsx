// "how many lasted, by score" from model/arbitrage_model/train.py,
// change these after training again
const TEST_LOOPS = 120_196;
const LASTED = [13.4, 17.6, 26.3, 39.0, 49.1, 59.2, 69.1, 79.2, 89.4, 97.8];

export function ScoreChart() {
  return (
    <section className="scores">
      <div className="title">
        <h2>Model's guess vs how many lasted</h2>
      </div>

      <ol>
        {LASTED.map((lasted, tenth) => (
          <li key={tenth}>
            <div className="column">
              <span className="bar" style={{ height: `${lasted}%` }}>
                <b>
                  {Math.round(lasted)}%<span className="hidden"> lasted</span>
                </b>
              </span>
            </div>

            <span className="score">
              <span className="hidden">when the guess was from </span>
              {tenth * 10}%
            </span>
          </li>
        ))}
      </ol>

      <p className="guess">Chance the model gave</p>

      <p className="caption">
        When the model gave a loop an 80 to 90% chance, the profit lasted{" "}
        {Math.round(LASTED[8]!)}% of the time. Tested on{" "}
        {TEST_LOOPS.toLocaleString("en-US")} loops it had never seen.
      </p>
    </section>
  );
}
