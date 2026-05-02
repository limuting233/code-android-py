from typing import Any


def success(data: Any = None) -> dict[str, Any]:
    return {"code": 0, "data": data, "message": "success"}


def fail(message: str, code: int = 500) -> dict[str, Any]:
    return {"code": code, "data": None, "message": message}
