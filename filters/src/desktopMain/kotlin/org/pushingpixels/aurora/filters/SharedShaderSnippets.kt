/*
 * Copyright 2020-2026 Aurora, Kirill Grouchnikov
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.pushingpixels.aurora.filters

// Simple hash-based noise functions for GLSL
internal val NoiseFunc = """
    float hash(vec2 p) {
        return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
    }
    
    float noise2(vec2 p) {
        vec2 i = floor(p);
        vec2 f = fract(p);
        f = f * f * (3.0 - 2.0 * f);
        float a = hash(i);
        float b = hash(i + vec2(1.0, 0.0));
        float c = hash(i + vec2(0.0, 1.0));
        float d = hash(i + vec2(1.0, 1.0));
        return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
    }
"""

/** Hash function for deterministic point placement per cell. */
internal val CellHashFunc = """
    float cellHash(int cubeX, int cubeY) {
        return hash(vec2(float(cubeX) * 127.1 + float(cubeY) * 311.7, float(cubeX) * 269.5 + float(cubeY) * 183.3));
    }
"""

/** Compute distance using configurable power metric (matching original Java). */
internal val ComputeDistanceFunc = """
    float computeDistance(float dx, float dy) {
        if (distancePower == 1.0)
            return dx + dy;
        else if (distancePower == 2.0)
            return sqrt(dx * dx + dy * dy);
        else
            return pow(pow(dx, distancePower) + pow(dy, distancePower), 1.0 / distancePower);
    }
"""

/** Check a single cell and update the three nearest results (matching original checkCube). */
internal val CheckCubeFunc = """
    float checkCube(float fx, float fy, int cubeX, int cubeY,
                   inout float r0d, inout float r0x, inout float r0y,
                   inout float r1d, inout float r1x, inout float r1y,
                   inout float r2d, inout float r2x, inout float r2y) {
        int numPoints;
        if (gridType == 0 || gridType > 4) { // RANDOM
            numPoints = 3;
        } else if (gridType == 1) { // SQUARE
            numPoints = 1;
        } else if (gridType == 2) { // HEXAGONAL
            numPoints = 1;
        } else if (gridType == 3) { // OCTAGONAL
            numPoints = 2;
        } else { // TRIANGULAR
            numPoints = 2;
        }

        for (int pt = 0; pt < 2; pt++) {
            if (pt >= numPoints) break;
            float px = 0.0, py = 0.0;
            float weight = 1.0;

            if (gridType == 0 || gridType > 4) { // RANDOM
                px = cellHash(cubeX, cubeY);
                py = hash(vec2(float(cubeX) * 173.1 + float(cubeY) * 293.7, float(cubeX) * 137.3 + float(cubeY) * 211.1));
            } else if (gridType == 1) { // SQUARE
                px = 0.5;
                py = 0.5;
                if (randomness > 0.0) {
                    px += randomness * (hash(vec2(float(cubeX) * 17.0, float(cubeY) * 31.0)) - 0.5);
                    py += randomness * (hash(vec2(float(cubeX) * 37.0, float(cubeY) * 53.0)) - 0.5);
                }
            } else if (gridType == 2) { // HEXAGONAL
                if (mod(float(cubeX), 2.0) == 0.0) {
                    px = 0.75;
                    py = 0.0;
                } else {
                    px = 0.75;
                    py = 0.5;
                }
                if (randomness > 0.0) {
                    px += randomness * noise2(vec2(271.0 * (float(cubeX) + px), 271.0 * (float(cubeY) + py)));
                    py += randomness * noise2(vec2(271.0 * (float(cubeX) + px) + 89.0, 271.0 * (float(cubeY) + py) + 137.0));
                }
            } else if (gridType == 3) { // OCTAGONAL
                if (pt == 0) { px = 0.207; py = 0.207; }
                else { px = 0.707; py = 0.707; weight = 1.6; }
                if (randomness > 0.0) {
                    px += randomness * noise2(vec2(271.0 * (float(cubeX) + px), 271.0 * (float(cubeY) + py)));
                    py += randomness * noise2(vec2(271.0 * (float(cubeX) + px) + 89.0, 271.0 * (float(cubeY) + py) + 137.0));
                }
            } else { // TRIANGULAR
                if (mod(float(cubeY), 2.0) == 0.0) {
                    if (pt == 0) { px = 0.25; py = 0.35; }
                    else { px = 0.75; py = 0.65; }
                } else {
                    if (pt == 0) { px = 0.75; py = 0.35; }
                    else { px = 0.25; py = 0.65; }
                }
                if (randomness > 0.0) {
                    px += randomness * noise2(vec2(271.0 * (float(cubeX) + px), 271.0 * (float(cubeY) + py)));
                    py += randomness * noise2(vec2(271.0 * (float(cubeX) + px) + 89.0, 271.0 * (float(cubeY) + py) + 137.0));
                }
            }

            float dx = abs(fx - px);
            float dy = abs(fy - py);
            dx *= weight;
            dy *= weight;

            float d = computeDistance(dx, dy);

            if (d < r0d) {
                r2d = r1d; r2x = r1x; r2y = r1y;
                r1d = r0d; r1x = r0x; r1y = r0y;
                r0d = d; r0x = float(cubeX) + px; r0y = float(cubeY) + py;
            } else if (d < r1d) {
                r2d = r1d; r2x = r1x; r2y = r1y;
                r1d = d; r1x = float(cubeX) + px; r1y = float(cubeY) + py;
            } else if (d < r2d) {
                r2d = d; r2x = float(cubeX) + px; r2y = float(cubeY) + py;
            }
        }
        return r2d;
    }
"""

/** Evaluate cellular noise at (nx, ny) — returns mat3 packing 9 values. */
internal val EvaluateFunc = """
    mat3 evaluate(float nx, float ny, float evalScale,
                 float r0x, float r0y,
                 float r1x, float r1y,
                 float r2x, float r2y) {
        float r0d = 1e10; float r1d = 1e10; float r2d = 1e10;

        vec2 p = vec2(nx, ny);
        vec2 grid = floor(p);
        float fx = p.x - grid.x;
        float fy = p.y - grid.y;

        float d = checkCube(fx, fy, int(grid.x), int(grid.y),
                           r0d, r0x, r0y, r1d, r1x, r1y, r2d, r2x, r2y);

        if (d > fy)
            d = checkCube(fx, fy + 1.0, int(grid.x), int(grid.y) - 1,
                         r0d, r0x, r0y, r1d, r1x, r1y, r2d, r2x, r2y);
        if (d > 1.0 - fy)
            d = checkCube(fx, fy - 1.0, int(grid.x), int(grid.y) + 1,
                         r0d, r0x, r0y, r1d, r1x, r1y, r2d, r2x, r2y);
        if (d > fx) {
            checkCube(fx + 1.0, fy, int(grid.x) - 1, int(grid.y),
                     r0d, r0x, r0y, r1d, r1x, r1y, r2d, r2x, r2y);
            if (d > fy)
                d = checkCube(fx + 1.0, fy + 1.0, int(grid.x) - 1, int(grid.y) - 1,
                             r0d, r0x, r0y, r1d, r1x, r1y, r2d, r2x, r2y);
            if (d > 1.0 - fy)
                d = checkCube(fx + 1.0, fy - 1.0, int(grid.x) - 1, int(grid.y) + 1,
                             r0d, r0x, r0y, r1d, r1x, r1y, r2d, r2x, r2y);
        }
        if (d > 1.0 - fx) {
            checkCube(fx - 1.0, fy, int(grid.x) + 1, int(grid.y),
                     r0d, r0x, r0y, r1d, r1x, r1y, r2d, r2x, r2y);
            if (d > fy)
                d = checkCube(fx - 1.0, fy + 1.0, int(grid.x) + 1, int(grid.y) - 1,
                             r0d, r0x, r0y, r1d, r1x, r1y, r2d, r2x, r2y);
            if (d > 1.0 - fy)
                d = checkCube(fx - 1.0, fy - 1.0, int(grid.x) + 1, int(grid.y) + 1,
                             r0d, r0x, r0y, r1d, r1x, r1y, r2d, r2x, r2y);
        }

        float t = f1 * r0d + f2 * r1d + f3 * r2d;

        if (angleCoefficient != 0.0) {
            float ang = atan(ny - r0y, nx - r0x);
            if (ang < 0.0) ang += 2.0 * 3.14159265358979323846;
            ang /= 4.0 * 3.14159265358979323846;
            t += angleCoefficient * ang;
        }

        if (gradientCoefficient != 0.0) {
            float a = 1.0 / (abs(r0y - ny) + abs(r0x - nx) + 0.001);
            t += gradientCoefficient * a;
        }

        return mat3(t, r0x, r1y,
                   r0d, r0y, r2x,
                   r1d, r1x, r2y);
    }
"""

