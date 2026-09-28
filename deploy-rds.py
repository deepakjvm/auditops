#!/usr/bin/env python3
"""Root CLI entrypoint to manage AWS RDS PostgreSQL."""

import sys
import subprocess
from pathlib import Path


def main():
    root_dir = Path(__file__).resolve().parent
    scripts_dir = root_dir / "server" / "scripts"

    action = sys.argv[1] if len(sys.argv) > 1 else "provision"

    if action in ("provision", "deploy", "up"):
        script = scripts_dir / "provision_rds.py"
        res = subprocess.run([sys.executable, str(script)] + sys.argv[2:])
        sys.exit(res.returncode)

    elif action in ("destroy", "down"):
        script = scripts_dir / "destroy_rds.py"
        res = subprocess.run([sys.executable, str(script)] + sys.argv[2:])
        sys.exit(res.returncode)

    elif action in ("pause", "stop", "resume", "start", "status", "info", "snapshot"):
        script = scripts_dir / "manage_rds.py"
        res = subprocess.run([sys.executable, str(script)] + sys.argv[1:])
        sys.exit(res.returncode)

    else:
        print("Usage: ./deploy-rds.py [provision|pause|stop|resume|start|status|snapshot|destroy]")
        print("")
        print("Commands:")
        print("  provision      - Provision PostgreSQL RDS instance via CloudFormation")
        print("  pause / stop   - Pause (stop) RDS instance to pause compute costs (preserves data, ~$0.07/day storage)")
        print("  resume / start - Resume (start) stopped RDS instance (takes ~1-2 mins)")
        print("  status         - Check if RDS is available or stopped")
        print("  snapshot       - Save a manual backup snapshot (pennies/month)")
        print("  destroy        - Delete RDS instance & stack completely ($0 ongoing cost)")
        sys.exit(1)


if __name__ == "__main__":
    main()
