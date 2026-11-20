"""Propagate the original equal-mass orbital variation over one Fourier period."""

import json
from math import pi, tau
from typing import TypedDict, cast

import numpy as np
from numpy.typing import NDArray

Array = NDArray[np.float64]


class Preset(TypedDict):
    name: str
    colors: list[int]
    coefficients: list[list[list[float]]]


def orbit(preset: Preset, samples: int) -> Array:
    coefficients = np.asarray(preset["coefficients"], dtype=np.float64)
    paths = np.zeros((samples, len(preset["colors"]), 2))
    indices = np.arange(samples, dtype=np.float64)
    for harmonic in range(1, coefficients.shape[2]):
        angle = harmonic * indices * 2 * pi / samples
        sine, cosine = np.sin(angle)[:, None], np.cos(angle)[:, None]
        paths[:, :, 0] += coefficients[0, :, harmonic] * sine
        paths[:, :, 0] += coefficients[1, :, harmonic] * cosine
        paths[:, :, 1] += coefficients[2, :, harmonic] * sine
        paths[:, :, 1] += coefficients[3, :, harmonic] * cosine
    return paths


def force_jacobians(paths: Array) -> Array:
    count = paths.shape[1]
    delta = paths[:, :, None, :] - paths[:, None, :, :]
    x, y = delta[..., 0], delta[..., 1]
    distance = np.sqrt(x * x + y * y)
    diagonal = np.arange(count)
    distance[:, diagonal, diagonal] = np.inf
    if np.any(distance == 0):
        raise ValueError("The Fourier paths contain a zero-distance encounter.")
    squared = distance * distance
    cubed = distance * distance * distance
    xx = (1 - 3 * x * x / squared) / cubed
    yy = (1 - 3 * y * y / squared) / cubed
    xy = (-3 * x * y / squared) / cubed
    for block in (xx, xy, yy):
        block[:, diagonal, diagonal] = -np.cumsum(block, axis=2)[:, :, -1]
    matrix = np.empty((len(paths), 2 * count, 2 * count))
    matrix[:, 0::2, 0::2] = xx
    matrix[:, 0::2, 1::2] = xy
    matrix[:, 1::2, 0::2] = xy
    matrix[:, 1::2, 1::2] = yy
    return matrix


def monodromy(paths: Array) -> Array:
    size = 2 * paths.shape[1]
    dt = tau / len(paths)
    matrix = np.eye(2 * size)
    x, v = matrix[:size], matrix[size:]
    try:
        with np.errstate(over="raise", invalid="raise", divide="raise"):
            for start in range(0, len(paths), 512):
                for force in force_jacobians(paths[start : start + 512]):
                    # Forward Euler evaluates both derivatives at the previous state.
                    change_v = force @ x
                    x += dt * v
                    v += dt * change_v
                if not np.isfinite(matrix).all():
                    raise FloatingPointError("Non-finite monodromy matrix.")
    except FloatingPointError as error:
        raise ValueError("The propagation exceeded its numerical range.") from error
    return matrix


def analyze(data: str, samples: int) -> str:
    if type(samples) is not int or not 100 <= samples <= 100_000:
        raise ValueError("Use a whole number from 100 to 100,000 steps per orbit.")
    preset = cast(Preset, json.loads(data))
    paths = orbit(preset, samples)
    matrix = monodromy(paths)
    try:
        eigenvalues = np.linalg.eigvals(matrix)
    except np.linalg.LinAlgError as error:
        raise ValueError("The matrix eigensolver could not converge.") from error
    markers = [
        [float(value.real), float(value.imag), float(abs(value))]
        for value in sorted(eigenvalues, key=lambda value: -abs(value))
    ]
    display_indices = np.linspace(0, samples, min(samples, 400) + 1, dtype=np.intp)
    display = paths[display_indices % samples].transpose(1, 0, 2)
    return json.dumps(
        {
            "name": preset["name"],
            "colors": preset["colors"],
            "samples": samples,
            "indices": display_indices.tolist(),
            "paths": display.tolist(),
            "dt": tau / samples,
            "matrix": matrix.tolist(),
            "multipliers": markers,
        },
        allow_nan=False,
    )
