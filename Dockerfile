FROM nginx:alpine
LABEL authors="artembahetkin"

COPY frontend/index.html styles.css script.js /usr/share/nginx/html/