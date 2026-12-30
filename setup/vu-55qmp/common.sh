# Shared by restore.sh and build-and-install.sh: reach the TV through the relay, starting one if needed.
# On a Mac, run these from the Terminal app itself. TV_IP=<address> is the TV's address on your network.
cd "$(dirname "$0")/../.."
: "${TV_IP:?Put TV_IP=<your TV's address> in front of the command}"
if ! nc -z 127.0.0.1 15555 2>/dev/null; then
  env -u TV_HOST -u TV_PORT tools/venv/bin/python -I tools/relay.py "$TV_IP" & RELAY=$!
  trap 'kill "$RELAY" 2>/dev/null' EXIT
  sleep 2
fi
# The undo records are filed under 127.0.0.1, so keep going through the relay.
export TV_HOST=127.0.0.1 TV_PORT=15555
