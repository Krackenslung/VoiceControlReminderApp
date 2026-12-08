FROM node:20-alpine

WORKDIR /app

# Install native dependencies for better-sqlite3
RUN apk add --no-cache python3 make g++

COPY package*.json ./
RUN npm ci

COPY . .

# Ensure data directory exists
RUN mkdir -p data

EXPOSE 3000

CMD ["npm", "start"]
