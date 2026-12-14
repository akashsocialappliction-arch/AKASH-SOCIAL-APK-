FROM python:3.11-slim
WORKDIR /app
COPY requirements.txt /app/requirements.txt
RUN pip install --no-cache-dir -r /app/requirements.txt
COPY app/signaling_server.py /app/app/signaling_server.py
COPY app/social_platform_engine.py /app/app/social_platform_engine.py
COPY app/sponsored_ads_engine.py /app/app/sponsored_ads_engine.py
ENV PORT=8080
ENV AKASH_DATA_DIR=/app/data
RUN mkdir -p /app/data
EXPOSE 8080
CMD ["python3", "/app/app/signaling_server.py"]
