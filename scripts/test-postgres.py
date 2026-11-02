#!/usr/bin/env python3
"""Run the application tests against a disposable local PostgreSQL cluster."""
import argparse
import os
from pathlib import Path
import shlex
import shutil
import socket
import subprocess
import tempfile


def main():
    root = Path(__file__).resolve().parent.parent
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--maven", default=str(root / "scripts/mvn-java25.sh"),
                        help="Maven executable (defaults to the JDK 25 launcher)")
    args = parser.parse_args()
    binaries = {}
    for name in ("initdb", "pg_ctl", "createdb"):
        binaries[name] = shutil.which(name)
        if binaries[name] is None:
            parser.error(f"{name} is required; install PostgreSQL and add its bin directory to PATH")
    log_dir = root / "target"
    log_dir.mkdir(exist_ok=True)
    postgres_env = {key: value for key, value in os.environ.items() if not key.startswith("PG")}
    postgres_env["PGSSLMODE"] = "disable"

    with tempfile.TemporaryDirectory(prefix="trippact-postgres-test-") as temporary:
        folder = Path(temporary)
        data = folder / "data"
        with socket.socket() as available:
            available.bind(("127.0.0.1", 0))
            port = available.getsockname()[1]
        started = False
        try:
            with (folder / "init.log").open("w") as initialization:
                subprocess.run([binaries["initdb"], "-D", str(data), "-U", "trippact_test",
                                "--auth=trust", "--no-locale", "--encoding=UTF8"],
                               check=True, stdout=initialization, stderr=subprocess.STDOUT)
            options = shlex.join(["-h", "127.0.0.1", "-p", str(port), "-k", str(folder)])
            subprocess.run([binaries["pg_ctl"], "-D", str(data), "-l", str(folder / "postgres.log"),
                            "-o", options, "-w", "start"], check=True, stdout=subprocess.DEVNULL, env=postgres_env)
            started = True
            database = "trippact_test_integration"
            # An explicit host/port selects this new server, never an existing service on 5432.
            subprocess.run([binaries["createdb"], "-h", "127.0.0.1", "-p", str(port),
                            "-U", "trippact_test", database], check=True, env=postgres_env)
            url = f"jdbc:postgresql://127.0.0.1:{port}/{database}"
            print("Running tests and packaging against an isolated PostgreSQL database...", flush=True)
            log = log_dir / "postgres-tests.log"
            command = [args.maven, "--batch-mode", "--no-transfer-progress", "-Ddebug=false",
                       f"-Dtrippact.test.postgres.url={url}",
                       "-Dtrippact.test.postgres.username=trippact_test", "package"]
            with log.open("w") as output:
                result = subprocess.run(command, cwd=root, stdout=output, stderr=subprocess.STDOUT)
            if result.returncode:
                print("\n".join(log.read_text().splitlines()[-45:]))
                raise SystemExit(result.returncode)
            for line in log.read_text().splitlines():
                if "Tests run:" in line or "BUILD SUCCESS" in line:
                    print(line)
            print(f"Full output: {log}")
        finally:
            if started:
                subprocess.run([binaries["pg_ctl"], "-D", str(data), "-m", "fast", "-w", "stop"],
                               check=True, stdout=subprocess.DEVNULL, env=postgres_env)
                print("Disposable PostgreSQL server stopped and test data removed.")


if __name__ == "__main__":
    main()
