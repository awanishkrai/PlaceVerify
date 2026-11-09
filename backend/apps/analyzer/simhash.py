"""
Pure-Python 64-bit Simhash algorithm for near-duplicate and scam-campaign detection.
Computes compact locality-sensitive hash representations with Hamming distance comparison.
"""

import hashlib
import re
from typing import List, Union


class Simhash:
    def __init__(self, text_or_tokens: Union[str, List[str]] = "", hashbits: int = 64):
        self.hashbits = hashbits
        if isinstance(text_or_tokens, str):
            tokens = self._tokenize(text_or_tokens)
        else:
            tokens = text_or_tokens
        self.value = self._build_by_tokens(tokens)

    def _tokenize(self, text: str) -> List[str]:
        text = text.lower()
        # Remove URLs and email addresses before tokenizing text structure
        text = re.sub(r"https?://\S+", "", text)
        text = re.sub(r"\S+@\S+", "", text)
        words = re.findall(r"[\w]{2,}", text)
        # Create unigrams and bigrams
        features = list(words)
        for i in range(len(words) - 1):
            features.append(f"{words[i]}_{words[i+1]}")
        return features

    def _string_hash(self, source: str) -> int:
        if not source:
            return 0
        h = hashlib.md5(source.encode("utf-8")).digest()
        # Convert first 8 bytes into 64-bit integer
        return int.from_bytes(h[:8], byteorder="big", signed=False)

    def _build_by_tokens(self, tokens: List[str]) -> int:
        v = [0] * self.hashbits
        for token in tokens:
            t_hash = self._string_hash(token)
            for i in range(self.hashbits):
                bitmask = 1 << i
                if t_hash & bitmask:
                    v[i] += 1
                else:
                    v[i] -= 1
        fingerprint = 0
        for i in range(self.hashbits):
            if v[i] > 0:
                fingerprint |= 1 << i
        return fingerprint

    def distance(self, other: "Simhash") -> int:
        """Hamming distance between two simhashes."""
        x = (self.value ^ other.value) & ((1 << self.hashbits) - 1)
        return bin(x).count("1")

    def similarity(self, other: "Simhash") -> float:
        """Normalized similarity between 0.0 (opposite) and 1.0 (identical)."""
        dist = self.distance(other)
        return round(1.0 - (dist / self.hashbits), 4)

    def to_hex(self) -> str:
        return f"{self.value:016x}"

    @classmethod
    def from_hex(cls, hex_str: str) -> "Simhash":
        inst = cls()
        inst.value = int(hex_str, 16)
        return inst

