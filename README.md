# Orbital Stability Simulator

[Run in your browser](https://pubino.github.io/stability-sim/).

The port uses the original Fourier coefficients and forward Euler update of
the equal-mass variational equations over one 2π period. The default of 50,000
steps comes from the Java Warp field. The sample count controls the step size
as in the Java calculation. The page shows the monodromy matrix, its
numerical Floquet multipliers, and a full-precision matrix download. The
multipliers depend on the discretization and the supplied Fourier data.

The Java menu contains 21 entries with complete Fourier paths. The nine
BorderCollie3 entries and Test2 lack complete paths and appear disabled.
The running Java calculation uses the same Euler update for every integrator
label. The browser presents that calculation directly.

The Python model runs in a Pyodide worker. The container suite checks the
port against the original Java app and exercises the browser controls.

### Browser development

```sh
docker-compose up --build preview
# Open http://localhost:8000
docker-compose run --build --rm js-check
docker-compose run --build --rm test
```

For a local test with JDK 25, uv and Node installed:

```sh
uv sync --locked --python 3.13.12
uv run python scripts/build_site.py
uv run playwright install --only-shell chromium
uv run python -m unittest discover -s tests -v
npm ci
npm run check
```

Part of [Prof. Robert Vanderbei's Java Applications](https://pubino.github.io/vanderbei-apps#stability-sim).

A Java-based simulation by Prof. Robert Vanderbei, Princeton University, for analyzing the stability of periodic N-body gravitational orbits. This tool computes the monodromy matrix (Floquet multipliers) to determine orbital stability.

## Overview

This simulation:
- Analyzes stability of various N-body choreographies and periodic orbits
- Computes the linearized flow matrix over one orbital period
- Supports multiple test configurations: Figure-8, Trefoil, Rosette, Border Collie, and more
- Uses numerical integration with LeapFrog or TrapNewt methods

## Running the Application

### Prerequisites

- Java 11 or later (tested with Java 25)

### Quick Start

From the `stability-sim` directory:

```bash
# Build and run
make run

# Or build the macOS app and double-click it
make app
open dist/StabilitySimulator.app
```

### Usage

1. Select a scenario from the **Instance** dropdown:
   - **FigureEight3**: Classic 3-body figure-8 choreography
   - **BorderCollie3**: 3-body Border Collie orbit
   - **Trefoil4/5**: 4 or 5 body trefoil configurations
   - **Rosette4**: 4-body rosette pattern
   - **Hill3_***: Hill problem variants
   - And many more...

2. Adjust parameters:
   - **dt**: Time step for numerical integration
   - **warp**: Number of path points per period
   - **n**: Number of bodies

3. Click **Start** to begin the stability computation
4. Results (Floquet/monodromy matrix) are printed to console

### Numerical Integrators

- **LeapFrog**: Symplectic integrator (default)
- **TrapNewt**: Trapezoidal Newton method

## Development

### Project Structure

```
stability-sim/
├── astro/galaxy/
│   ├── Stability.java      # Main application (JApplet-based GUI)
│   ├── StabCanv.java       # Computation canvas and matrix evolution
│   ├── Body.java           # 2D celestial body class
│   └── Data.java           # Initial conditions for various orbits
├── myutil/
│   ├── AppletFrame.java    # Frame wrapper for running applets standalone
│   ├── GL.java             # Graphics library for 2D drawing
│   ├── SL.java             # String/number parsing utilities
│   └── Format.java         # Number formatting utilities
├── scripts/
│   ├── build.sh            # Build JAR file
│   ├── create-app-bundle.sh# Create macOS .app bundle
│   ├── setup-notarization.sh# Setup Apple credentials
│   └── sign-and-notarize.sh# Sign and notarize for distribution
├── Makefile                # Build automation
├── README.md
└── .gitignore
```

### Building with Make

```bash
make           # Build JAR file
make app       # Build macOS app bundle
make run       # Build and run
make clean     # Clean build artifacts
make distclean # Clean everything
```

## Scientific Background

### Stability Analysis

For periodic orbits in gravitational N-body problems, stability is determined by the eigenvalues of the monodromy matrix (also called the Floquet matrix). This matrix describes how small perturbations evolve over one complete orbital period.

If all eigenvalues have magnitude less than or equal to 1, the orbit is stable. Eigenvalues with magnitude greater than 1 indicate exponential divergence.

### N-Body Choreographies

A choreography is a periodic solution where all bodies follow the same path with equal time spacing. The famous Figure-8 solution (Chenciner & Montgomery, 2000) is one example. This simulator can analyze the stability of various choreographic solutions.

## History

This simulator was originally written as a Java Applet for web browsers. It has been updated to run as a standalone desktop application.
