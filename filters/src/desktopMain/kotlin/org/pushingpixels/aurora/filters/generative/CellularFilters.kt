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
package org.pushingpixels.aurora.filters.generative

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * Grid type for cellular noise in [CrystallizeFilter].
 * Determines the arrangement of sample points within each grid cell.
 */
enum class GridType {
    /** Fully random point placement (Poisson-like distribution). */
    Random,
    /** Single point at the center of each square cell. */
    Square,
    /** Single point in a hexagonal lattice pattern. */
    Hexagonal,
    /** Two points per cell forming an octagonal pattern. */
    Octagonal,
    /** Two points per cell forming a triangular pattern. */
    Triangular
}
