import asyncio
import json
import logging
import os
from contextlib import asynccontextmanager

from aiokafka import AIOKafkaConsumer, AIOKafkaProducer
from fastapi import FastAPI
from pydantic import BaseModel

from classifier import predict

log = logging.getLogger("ai-service")
logging.basicConfig(level=logging.INFO)
BOOTSTRAP = os.getenv("KAFKA_BOOTSTRAP", "localhost:9092")


async def consume_loop():
    """complaint.created -> classify -> complaint.classified. Reconnects if Kafka is unavailable."""
    while True:
        consumer = AIOKafkaConsumer(
            "complaint.created", bootstrap_servers=BOOTSTRAP,
            group_id="ai-service", auto_offset_reset="earliest",
        )
        producer = AIOKafkaProducer(bootstrap_servers=BOOTSTRAP)
        try:
            await consumer.start()
            await producer.start()
            log.info("Connected to Kafka, waiting for complaints")
            async for msg in consumer:
                try:
                    evt = json.loads(msg.value)
                    result = predict(f"{evt.get('title', '')}. {evt.get('description', '')}")
                    out = {"complaintId": evt["id"], **result}
                    await producer.send_and_wait("complaint.classified", json.dumps(out).encode())
                    log.info("Classified complaint %s -> %s", evt["id"], result)
                except Exception:
                    log.exception("Failed to process message")
        except asyncio.CancelledError:
            raise
        except Exception as e:
            log.warning("Kafka not ready (%s), retrying in 5s", e)
            await asyncio.sleep(5)
        finally:
            for c in (consumer, producer):
                try:
                    await c.stop()
                except Exception:
                    pass


@asynccontextmanager
async def lifespan(app: FastAPI):
    task = asyncio.create_task(consume_loop())
    yield
    task.cancel()


app = FastAPI(title="CivicPulse AI Service", lifespan=lifespan)


class ClassifyRequest(BaseModel):
    text: str


@app.get("/health")
def health():
    return {"status": "ok"}


@app.post("/classify")
def classify(req: ClassifyRequest):
    return predict(req.text)
