FROM python:3.11-slim
WORKDIR /model

# lightgbm needs it
RUN apt-get update && apt-get install -y --no-install-recommends libgomp1 && rm -rf /var/lib/apt/lists/*

COPY pyproject.toml ./
COPY arbitrage_model arbitrage_model
RUN pip install --no-cache-dir -e .

COPY trained trained
CMD ["uvicorn", "arbitrage_model.scorer:app", "--host", "0.0.0.0", "--log-level", "warning"]
