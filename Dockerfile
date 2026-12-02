FROM python:3.11-slim
WORKDIR /app
COPY app/signaling_server.py /app/app/signaling_server.py
ENV PORT=8080
EXPOSE 8080
CMD ["python3", "/app/app/signaling_server.py"]
