#!/bin/bash
# simple load test driver - forward webui service port before running or update URL
URL="${1:-http://localhost:8080/webui/login}"
COUNT=${2:-200}
for i in $(seq 1 $COUNT); do
  curl -s -o /dev/null -w "%{http_code}\n" $URL &
  sleep 0.02
done
wait
echo "done"
