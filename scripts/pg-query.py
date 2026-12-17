"""Minimal PostgreSQL client: arbitrary SELECT without psql.
Usage: py scripts/pg-query.py "SELECT ...;"
"""
import socket
import struct
import sys


def recv_exact(sock, n):
    data = b""
    while len(data) < n:
        chunk = sock.recv(n - len(data))
        if not chunk:
            raise ConnectionError("closed")
        data += chunk
    return data


def read_messages(sock):
    rows = []
    while True:
        tag = recv_exact(sock, 1)
        length = struct.unpack("!I", recv_exact(sock, 4))[0]
        body = recv_exact(sock, length - 4) if length > 4 else b""
        if tag == b"D":
            count = struct.unpack("!H", body[:2])[0]
            pos, values = 2, []
            for _ in range(count):
                n = struct.unpack("!i", body[pos:pos + 4])[0]
                pos += 4
                values.append(None if n < 0 else body[pos:pos + n].decode("utf-8", "replace"))
                pos += max(n, 0)
            rows.append(values)
        elif tag == b"E":
            raise RuntimeError(body[1:].decode("utf-8", "replace"))
        elif tag == b"Z":
            return rows


sql = sys.argv[1] if len(sys.argv) > 1 else "SELECT 1;"
sock = socket.create_connection(("127.0.0.1", 5432), timeout=10)
params = b"user\x00tafakkur\x00database\x00tafakkur\x00\x00"
sock.sendall(struct.pack("!II", 8 + len(params), 196608) + params)
read_messages(sock)
payload = sql.encode() + b"\x00"
sock.sendall(b"Q" + struct.pack("!I", 4 + len(payload)) + payload)
for row in read_messages(sock):
    print(" | ".join("-" if v is None else v for v in row))
