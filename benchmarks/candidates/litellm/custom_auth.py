"""Local identities for the bench: one granted client and one client without any right."""

import os
import secrets

from litellm.proxy._types import ProxyException, UserAPIKeyAuth


def _matches(api_key: str, variable: str) -> bool:
    expected = os.environ.get(variable, "")
    return bool(expected) and secrets.compare_digest(api_key.encode(), expected.encode())


async def user_api_key_auth(request, api_key: str | None) -> UserAPIKeyAuth:
    api_key = api_key or ""
    if _matches(api_key, "BENCH_TOKEN_ARGOS"):
        # One running and four waiting requests, as in the proposed contract.
        return UserAPIKeyAuth(api_key=api_key, user_id="argos", models=["resume-local"], max_parallel_requests=5)
    if _matches(api_key, "BENCH_TOKEN_MORPHEUS"):
        raise ProxyException(message="Forbidden", type="auth_error", param=None, code=403)
    raise ProxyException(message="Unauthenticated", type="auth_error", param=None, code=401)
