FROM node:20-alpine
WORKDIR /app
COPY backend/server.js ./server.js
ENV PORT=8787
ENV DATA=/data/data.json
EXPOSE 8787
CMD ["node", "server.js"]
