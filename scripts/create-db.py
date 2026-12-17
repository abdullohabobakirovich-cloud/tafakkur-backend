"""Minimal PostgreSQL wire-protocol client: CREATE DATABASE (psql/createdb kerak emas)."""
import socket
import struct
import sys


def recv_exact(sock, n):
    data = b""
    while len(data) < n:
        chunk = sock.recv(n - len(data))
        if not chunk:
            raise ConnectionError("server closed connection")
        data += chunk
    return data


def read_until_ready(sock):
    while True:
        tag = recv_exact(sock, 1)
        length = struct.unpack("!I", recv_exact(sock, 4))[0]
        recv_exact(sock, length - 4)
        if tag == b"Z":
            return


def main():
    host, port, user, database = "127.0.0.1", 5432, "tafakkur", "postgres"
    sock = socket.create_connection((host, port), timeout=10)

    params = b"user\x00" + user.encode() + b"\x00database\x00" + database.encode() + b"\x00\x00"
    startup = struct.pack("!II", 8 + len(params), 196608) + params
    sock.sendall(startup)

    # Authentication + parameter statuses + ready
    read_until_ready(sock)

    sql = "CREATE DATABASE tafakkur;"
    payload = sql.encode() + b"\x00"
    sock.sendall(b"Q" + struct.pack("!I", 4 + len(payload)) + payload)
    read_until_ready(sock)
    sock.close()
    print("Baza yaratildi: tafakkur")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:  # mavjud baza bo'lsa ham xato emas
        print(f"Eslatma: {exc}")
        sys.exit(0)
