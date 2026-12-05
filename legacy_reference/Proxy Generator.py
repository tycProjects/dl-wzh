#!/usr/bin/env python3
import os
import sys
import threading
import socket
import requests
from concurrent.futures import ThreadPoolExecutor, as_completed
from rich.console import Console
from rich.prompt import Prompt
from rich.progress import Progress, SpinnerColumn, BarColumn, TextColumn

# Try to import PySocks (installed via pip install pysocks)
HAS_PYSOCKS = True
try:
    import socks as pysocks  # PySocks exposes module name 'socks'
except Exception:
    HAS_PYSOCKS = False

# ================= CONFIG =================
# Termux shared storage path: /storage/emulated/0
DEFAULT_SHARED = "/storage/emulated/0/Proxy"
HOME_FALLBACK = os.path.expanduser("~/Proxy")
TIMEOUT = 7
NETFLIX_TEST_URL = "https://www.netflix.com/title/80057281"

PROXY_SOURCES = {
    "http": [
        "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/http.txt",
        "https://raw.githubusercontent.com/monosans/proxy-list/main/proxies/http.txt",
        "https://raw.githubusercontent.com/clarketm/proxy-list/master/proxy-list-raw.txt",
        "https://raw.githubusercontent.com/jetkai/proxy-list/main/online-proxies/txt/proxies-http.txt",
        "https://raw.githubusercontent.com/sunny9577/proxy-scraper/master/proxies.txt",
    ],
    "https": [
        "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/https.txt",
        "https://raw.githubusercontent.com/monosans/proxy-list/main/proxies/https.txt",
    ],
    "socks4": [
        "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/socks4.txt",
    ],
    "socks5": [
        "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/socks5.txt",
    ],
}
# =========================================

console = Console()
lock = threading.Lock()
working_proxies = []
target_amount = 0
existing_proxies = set()


def detect_save_dir():
    """Detect best directory to save proxies on Termux."""
    # if the shared storage exists and is writable, use it; otherwise use home fallback
    if os.path.isdir("/storage/emulated/0"):
        # make sure we can write there
        try:
            os.makedirs(DEFAULT_SHARED, exist_ok=True)
            testfile = os.path.join(DEFAULT_SHARED, ".termux_write_test")
            with open(testfile, "w") as f:
                f.write("x")
            os.remove(testfile)
            return DEFAULT_SHARED
        except Exception:
            pass
    # fallback to home
    os.makedirs(HOME_FALLBACK, exist_ok=True)
    return HOME_FALLBACK


SAVE_DIR = detect_save_dir()


def setup():
    os.makedirs(SAVE_DIR, exist_ok=True)


# ================= FETCH PROXIES =================
def fetch_proxies(proxy_type):
    proxies = set()
    session = requests.Session()
    session.headers.update({"User-Agent": "Mozilla/5.0"})
    for url in PROXY_SOURCES.get(proxy_type, []):
        try:
            r = session.get(url, timeout=10)
            if r.ok:
                for line in r.text.splitlines():
                    line = line.strip()
                    if ":" in line and len(line.split(":")) == 2:
                        proxies.add(line)
        except Exception:
            # ignore fetch errors
            pass
    return list(proxies)


# ================= NETFLIX CHECK =================
def netflix_http(proxy, proxy_type):
    """
    For http/https proxies use requests with proxies dict.
    This requires pysocks only when using SOCKS scheme with requests.
    """
    proxies = {"http": f"{proxy_type}://{proxy}", "https": f"{proxy_type}://{proxy}"}
    try:
        r = requests.get(
            NETFLIX_TEST_URL,
            proxies=proxies,
            timeout=TIMEOUT,
            headers={"User-Agent": "Mozilla/5.0"},
            allow_redirects=True,
        )
        # treat 200/301/302 as success
        return r.status_code in (200, 301, 302)
    except Exception:
        return False


def netflix_socks(proxy, version):
    """
    If PySocks is installed, perform a SOCKS connect test to netflix host (TCP).
    If PySocks is not available, fall back to a TCP connect to the proxy (less strict).
    """
    try:
        ip, port_s = proxy.split(":")
        port = int(port_s)
    except Exception:
        return False

    if HAS_PYSOCKS:
        try:
            s = pysocks.socksocket()
            s.set_proxy(pysocks.SOCKS4 if version == "socks4" else pysocks.SOCKS5, ip, port)
            s.settimeout(TIMEOUT)
            # Attempt to open a TCP connection to Netflix on port 443 via the proxy.
            s.connect(("www.netflix.com", 443))
            s.close()
            return True
        except Exception:
            return False
    else:
        # PySocks missing: do a basic TCP acceptability test to the proxy itself.
        # This only checks the proxy is reachable, not that it proxies Netflix correctly.
        try:
            with socket.create_connection((ip, port), timeout=TIMEOUT):
                return True
        except Exception:
            return False


def check_proxy(proxy, proxy_type):
    """
    Single proxy check. Returns proxy string on success, else None.
    This function is thread-safe (returns a value instead of mutating globals directly).
    """
    global target_amount

    # quick bail if already reached in the global list
    with lock:
        if target_amount and len(working_proxies) >= target_amount:
            return None

    try:
        ok = False
        if proxy_type in ("http", "https"):
            ok = netflix_http(proxy, proxy_type)
        else:
            # socks4 or socks5
            ok = netflix_socks(proxy, proxy_type)

        if not ok:
            return None

        with lock:
            if target_amount and len(working_proxies) >= target_amount:
                return None
            if proxy in existing_proxies or proxy in working_proxies:
                return None
            # else append and return
            working_proxies.append(proxy)
        # print working proxy to stdout so user sees it live
        console.print(f"[green]{proxy}[/green]")
        return proxy
    except Exception:
        return None


# ================= GENERATOR =================
def proxy_generator():
    global working_proxies, target_amount, existing_proxies
    working_proxies = []
    existing_proxies = set()

    proxy_type = Prompt.ask("Proxy type", choices=["http", "https", "socks4", "socks5"])
    requested_amount = int(Prompt.ask("Enter Amount Proxy To Generate"))
    target_amount = requested_amount

    out_path = os.path.join(SAVE_DIR, f"{proxy_type}.txt")
    if os.path.exists(out_path):
        try:
            with open(out_path, "r", errors="ignore") as ef:
                existing_proxies = {x.strip() for x in ef if ":" in x}
        except Exception:
            existing_proxies = set()

    proxies = fetch_proxies(proxy_type)
    console.print(f"[+] Loaded {len(proxies)} proxies from sources\n")

    # remove duplicates already saved
    before_count = len(proxies)
    if existing_proxies:
        proxies = [p for p in proxies if p not in existing_proxies]
        removed = before_count - len(proxies)
        if removed:
            console.print(f"[yellow]Removed {removed} proxies already in {out_path}[/yellow]")

    if not proxies:
        console.print(f"[red]No new candidate proxies available (all candidates already exist in {out_path}).[/red]")
        return

    if len(proxies) < target_amount:
        console.print(f"[yellow]Only {len(proxies)} new proxies available (requested {target_amount}). Adjusting target to {len(proxies)}.[/yellow]")
        target_amount = len(proxies)

    # limit concurrency to reasonable number for phones
    max_workers = min(50, (os.cpu_count() or 2) * 5, len(proxies))

    with Progress(SpinnerColumn(), BarColumn(), TextColumn("{task.percentage:>3.0f}%"), transient=True) as progress:
        task = progress.add_task("Checking proxies...", total=len(proxies))
        futures = []
        with ThreadPoolExecutor(max_workers=max_workers) as ex:
            for proxy in proxies:
                # stop early if reached target
                with lock:
                    if target_amount and len(working_proxies) >= target_amount:
                        break
                futures.append(ex.submit(check_proxy, proxy, proxy_type))

            for fut in as_completed(futures):
                progress.update(task, advance=1)
                # if we've reached target we can skip waiting for remaining results to be appended, but we should still let threads finish gracefully
                with lock:
                    if target_amount and len(working_proxies) >= target_amount:
                        # we continue updating progress until all tasks signal completion in the loop above
                        pass

    # Merge existing + newly found working proxies, keep unique
    final_set = existing_proxies.union(working_proxies)
    os.makedirs(SAVE_DIR, exist_ok=True)
    try:
        with open(out_path, "w", errors="ignore") as f:
            f.write("\n".join(sorted(final_set)))
    except Exception as e:
        console.print(f"[red]Failed to save to {out_path}: {e}[/red]")
        # fallback: save to home
        fallback = os.path.join(HOME_FALLBACK, f"{proxy_type}.txt")
        with open(fallback, "w", errors="ignore") as f:
            f.write("\n".join(sorted(final_set)))
        console.print(f"[yellow]Saved to fallback: {fallback}[/yellow]")

    console.print(
        f"\n[green]Done[/green] → {len(working_proxies)} new working proxies saved (total in file: {len(final_set)})\n"
        f"[cyan]{out_path}[/cyan]\n"
    )


# ================= CHECKER =================
def proxy_checker():
    global working_proxies
    working_proxies = []

    file_path = Prompt.ask("Enter proxy file path (e.g. /storage/emulated/0/Proxy/http.txt)")
    file_path = os.path.expanduser(file_path)
    file_path = os.path.abspath(file_path)

    # create parent dir if missing
    parent = os.path.dirname(file_path)
    if parent and not os.path.exists(parent):
        try:
            os.makedirs(parent, exist_ok=True)
            console.print(f"[yellow]Created directory:[/yellow] {parent}")
        except Exception as e:
            console.print(f"[red]Failed to create directory {parent}: {e}[/red]")
            return

    proxies = []
    if os.path.exists(file_path):
        with open(file_path, "r", errors="ignore") as f:
            proxies = [x.strip() for x in f if ":" in x]
    else:
        text = Prompt.ask("File not found — paste proxies now (one per line), or leave empty to cancel")
        if not text:
            console.print("[red]Cancelled[/red]")
            return
        proxies = [x.strip() for x in text.splitlines() if ":" in x]

    name = file_path.lower()
    proxy_type = "http"
    if "socks5" in name:
        proxy_type = "socks5"
    elif "socks4" in name:
        proxy_type = "socks4"
    elif "https" in name:
        proxy_type = "https"

    console.print(f"[+] Detected {proxy_type.upper()} | {len(proxies)} proxies\n")

    max_workers = min(50, (os.cpu_count() or 2) * 5, len(proxies))
    with Progress(SpinnerColumn(), BarColumn(), TextColumn("{task.percentage:>3.0f}%"), transient=True) as progress:
        task = progress.add_task("Checking proxies...", total=len(proxies))
        futures = []
        with ThreadPoolExecutor(max_workers=max_workers) as ex:
            for proxy in proxies:
                futures.append(ex.submit(check_proxy, proxy, proxy_type))
            for fut in as_completed(futures):
                progress.update(task, advance=1)

    # ensure parent directory exists
    if parent:
        os.makedirs(parent, exist_ok=True)

    try:
        with open(file_path, "w", errors="ignore") as f:
            f.write("\n".join(working_proxies))
    except Exception as e:
        console.print(f"[red]Failed to write checked results to {file_path}: {e}[/red]")

    console.print(f"\n[green]Done[/green] → Dead proxies removed\n")


# ================= MAIN MENU =================
def main():
    setup()
    console.print("[bold cyan]Termux Proxy Tool[/bold cyan]")
    if SAVE_DIR == DEFAULT_SHARED:
        console.print(f"[green]Using shared storage path:[/green] {SAVE_DIR}")
    else:
        console.print(f"[yellow]Shared storage not writable — saving inside home:[/yellow] {SAVE_DIR}")

    if not HAS_PYSOCKS:
        console.print("[yellow]Note: pysocks (PySocks) not installed — SOCKS checks will be a simple TCP reachability test. Install pysocks for full SOCKS4/5 testing.[/yellow]")

    while True:
        console.print("\n[bold cyan]Please Select:[/bold cyan]")
        console.print("[1] Proxy Generator\n[2] Proxy Checker\n[3] Exit")

        choice = Prompt.ask("Option", choices=["1", "2", "3"])
        if choice == "1":
            proxy_generator()
        elif choice == "2":
            proxy_checker()
        else:
            console.print("Goodbye.")
            break


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        console.print("\n[red]Interrupted by user[/red]")
        sys.exit(0)