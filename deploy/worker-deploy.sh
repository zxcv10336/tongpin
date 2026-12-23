#!/bin/bash
# Cloudflare Worker + D1 一键部署（需要浏览器点一次 wrangler login）
set -e
cd "$(dirname "$0")/.."
echo "› 1/4 登录 Cloudflare"
npx --yes wrangler@3 login
echo "› 2/4 建 D1 库（已存在会报错，可忽略）"
npx --yes wrangler@3 d1 create tongpin || true
echo "› 3/4 建表"
npx --yes wrangler@3 d1 execute tongpin --remote --file=backend/schema.sql
echo "› 4/4 发布"
npx --yes wrangler@3 deploy
echo
echo "把 https://tongpin.<你的子域>.workers.dev 填进管理端「外部服务器」，并把「内置服务器」关掉。"
