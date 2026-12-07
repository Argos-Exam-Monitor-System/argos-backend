#!/usr/bin/env python3
"""Gera dois eventos sintéticos assinados para o roteiro local da T35; não envia nada."""

import argparse
import base64
import datetime
import getpass
import hashlib
import hmac
import json
import uuid

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("connection_id", type=uuid.UUID)
parser.add_argument("--blacklist-version", type=int, default=1)
args = parser.parse_args()
key = base64.b64decode(getpass.getpass("hmac_key do heartbeat (entrada oculta): "), validate=True)
at = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
events = []
previous = "0" * 64
for sequence, event_type, classification, data in [
    (1, "window_focus_changed", "record", {"window_title": "Prova sintetica"}),
    (2, "network_changed", "alert", {}),
]:
    event = {
        "id": str(uuid.uuid4()),
        "connection_id": str(args.connection_id),
        "sequence": sequence,
        "occurred_at": at,
        "type": event_type,
        "classification": classification,
        "blacklist_version": args.blacklist_version,
        "data": data,
    }
    # Dados deliberadamente simples: serialização coincide com RFC 8785 neste subconjunto.
    canonical_data = json.dumps(data, sort_keys=True, separators=(",", ":"), ensure_ascii=False)
    message = "\n".join([
        previous, event["id"], event["connection_id"], str(sequence), at,
        event_type, classification, "", str(args.blacklist_version), canonical_data, "", "",
    ])
    previous = hmac.new(key, message.encode(), hashlib.sha256).hexdigest()
    event["hmac"] = previous
    events.append(event)
print(json.dumps({"events": events}, ensure_ascii=False, indent=2))
