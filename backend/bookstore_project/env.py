import os


def load_env(*paths):
    """Read KEY=value files into the environment; variables that are already set win."""
    for path in paths:
        if not path.is_file():
            continue
        for line in path.read_text(encoding="utf-8").splitlines():
            name, separator, value = line.strip().partition("=")
            name, value = name.strip(), value.strip()
            if not separator or not name or name.startswith("#"):
                continue
            if len(value) > 1 and value[0] == value[-1] and value[0] in "'\"":
                value = value[1:-1]
            os.environ.setdefault(name, value)
