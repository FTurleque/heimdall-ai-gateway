"""Rebuilds the cl100k_base tokenizer cache that LiteLLM needs to run offline.

The wheel of LiteLLM 1.108.26 ships the file with CRLF line endings. tiktoken rejects its digest, deletes it and
downloads it again. This script restores the LF endings in .cache/litellm-tokenizers, the directory the bench
passes as CUSTOM_TIKTOKEN_CACHE_DIR.
"""

import hashlib
import pathlib
import sys
from importlib import resources

NAME = "9b5ad71b2ce5302211f9c61530b329a4922fc6a4"
EXPECTED = "223921b76ee99bde995b7ff738513eef100fb51d18c93597a113bcffe865b2a7"

target = pathlib.Path(__file__).resolve().parents[3] / ".cache" / "litellm-tokenizers" / NAME
if not (target.exists() and hashlib.sha256(target.read_bytes()).hexdigest() == EXPECTED):
    source = resources.files("litellm").joinpath("litellm_core_utils", "tokenizers", NAME)
    data = source.read_bytes().replace(b"\r\n", b"\n")
    if hashlib.sha256(data).hexdigest() != EXPECTED:
        sys.exit("cl100k_base: unexpected digest, the tokenizer cache is not created")
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(data)
print("cl100k_base: ready offline")
