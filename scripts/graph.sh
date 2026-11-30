#!/usr/bin/env bash
# Optional developer tool: a local, code-only knowledge graph of this project.
# Nothing is sent to an AI model or other service. Not used by the build or Docker.
#
#   bash scripts/graph.sh build              first build: graph, report, Obsidian notes
#   bash scripts/graph.sh refresh            after code changes
#   bash scripts/graph.sh refresh --force    after deleting or moving code
#   bash scripts/graph.sh query "how are invoices paid" --budget 800
#   bash scripts/graph.sh affected "InvoiceRepository" --depth 1
#   bash scripts/graph.sh explain "PaymentServiceImpl.java"
set -euo pipefail

VERSION=0.9.123
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/bin:$PATH"
export GRAPHIFY_BACKEND=none GRAPHIFY_QUERY_LOG_DISABLE=1

# Installs the pinned version when it is missing (a new Cowork sandbox starts without it).
if [ "$(graphify --version 2>/dev/null || true)" != "graphify $VERSION" ]; then
  echo "Installing Graphify $VERSION..." >&2
  if command -v uv >/dev/null; then
    uv tool install --force --python 3.12 "graphifyy[sql]==$VERSION" >&2
  elif command -v pipx >/dev/null; then
    pipx install --force "graphifyy[sql]==$VERSION" >&2
  else
    echo "Install uv first (https://docs.astral.sh/uv/), for example: brew install uv" >&2
    exit 1
  fi
fi

vault() {
  graphify export obsidian --dir graphify-out/obsidian
}

command=${1:-}
[ $# -gt 0 ] && shift
case "$command" in
  build)
    graphify extract . --code-only "$@"
    graphify cluster-only . --no-label
    vault
    ;;
  refresh)
    graphify update . "$@"
    graphify cluster-only . --no-label
    vault
    ;;
  query | explain | affected | path | god-nodes | cycles)
    if [ ! -f graphify-out/graph.json ]; then
      echo "No graph yet. Run: bash scripts/graph.sh build" >&2
      exit 1
    fi
    graphify "$command" "$@"
    ;;
  *)
    sed -n '2,11p' "scripts/graph.sh" >&2
    exit 2
    ;;
esac
