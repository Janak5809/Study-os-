package com.example.data.remote

import com.example.data.model.CardType
import com.example.data.model.Chapter
import com.example.data.model.ExamMode
import com.example.data.model.Flashcard
import com.example.data.model.Formula
import com.example.data.model.MasteryStatus
import com.example.data.model.Subject
import com.example.domain.DateUtils

object StarterCurriculum {
    val subjects: List<Pair<String, Subject>> = listOf(
        "phy" to Subject(name = "Physics", code = "PHY", colorHex = "#38BDF8", sortOrder = 0),
        "chem" to Subject(name = "Chemistry", code = "CHEM", colorHex = "#34D399", sortOrder = 1),
        "math" to Subject(name = "Mathematics", code = "MATH", colorHex = "#A78BFA", sortOrder = 2)
    )

    fun chapters(): List<Pair<String, Chapter>> {
        val allTags = listOf(ExamMode.JEE_MAIN.name, ExamMode.JEE_ADVANCED.name, ExamMode.MHT_CET.name, ExamMode.HSC_BOARD.name)
        val today = DateUtils.todayKey()
        return listOf(
            // Physics (Class 12 core)
            "phy_rot" to Chapter(subjectId = "phy", subjectName = "Physics", title = "Rotational Dynamics", examTags = allTags, estimatedHours = 10.0, masteryStatus = MasteryStatus.LEARNING.name, nextRevisionDate = today, sortOrder = 0, starterData = true),
            "phy_elec" to Chapter(subjectId = "phy", subjectName = "Physics", title = "Electrostatics", examTags = allTags, estimatedHours = 12.0, masteryStatus = MasteryStatus.NEEDS_REVISION.name, nextRevisionDate = today, sortOrder = 1, starterData = true),
            "phy_curr" to Chapter(subjectId = "phy", subjectName = "Physics", title = "Current Electricity", examTags = allTags, estimatedHours = 9.0, masteryStatus = MasteryStatus.NOT_STARTED.name, sortOrder = 2, starterData = true),
            "phy_mag" to Chapter(subjectId = "phy", subjectName = "Physics", title = "Magnetic Effects & EMI", examTags = allTags, estimatedHours = 11.0, masteryStatus = MasteryStatus.NOT_STARTED.name, sortOrder = 3, starterData = true),
            "phy_ac" to Chapter(subjectId = "phy", subjectName = "Physics", title = "AC Circuits", examTags = allTags, estimatedHours = 6.0, masteryStatus = MasteryStatus.NOT_STARTED.name, sortOrder = 4, starterData = true),
            "phy_opt" to Chapter(subjectId = "phy", subjectName = "Physics", title = "Wave Optics", examTags = allTags, estimatedHours = 8.0, masteryStatus = MasteryStatus.NOT_STARTED.name, sortOrder = 5, starterData = true),
            "phy_mod" to Chapter(subjectId = "phy", subjectName = "Physics", title = "Dual Nature & Semiconductors", examTags = allTags, estimatedHours = 9.0, masteryStatus = MasteryStatus.NOT_STARTED.name, sortOrder = 6, starterData = true),
            // Chemistry (Class 12 core)
            "chem_sol" to Chapter(subjectId = "chem", subjectName = "Chemistry", title = "Solutions", examTags = allTags, estimatedHours = 7.0, masteryStatus = MasteryStatus.UNDERSTOOD.name, nextRevisionDate = DateUtils.dateKeyOffset(2), sortOrder = 0, starterData = true),
            "chem_ec" to Chapter(subjectId = "chem", subjectName = "Chemistry", title = "Electrochemistry", examTags = allTags, estimatedHours = 9.0, masteryStatus = MasteryStatus.LEARNING.name, nextRevisionDate = today, sortOrder = 1, starterData = true),
            "chem_kin" to Chapter(subjectId = "chem", subjectName = "Chemistry", title = "Chemical Kinetics", examTags = allTags, estimatedHours = 7.5, masteryStatus = MasteryStatus.NOT_STARTED.name, sortOrder = 2, starterData = true),
            "chem_coord" to Chapter(subjectId = "chem", subjectName = "Chemistry", title = "Coordination Compounds", examTags = allTags, estimatedHours = 8.0, masteryStatus = MasteryStatus.NOT_STARTED.name, sortOrder = 3, starterData = true),
            "chem_halo" to Chapter(subjectId = "chem", subjectName = "Chemistry", title = "Halogen Derivatives", examTags = allTags, estimatedHours = 8.5, masteryStatus = MasteryStatus.NOT_STARTED.name, sortOrder = 4, starterData = true),
            "chem_ald" to Chapter(subjectId = "chem", subjectName = "Chemistry", title = "Aldehydes, Ketones & Acids", examTags = allTags, estimatedHours = 11.0, masteryStatus = MasteryStatus.NOT_STARTED.name, sortOrder = 5, starterData = true),
            // Mathematics (Class 12 core)
            "math_mat" to Chapter(subjectId = "math", subjectName = "Mathematics", title = "Matrices & Determinants", examTags = allTags, estimatedHours = 8.0, masteryStatus = MasteryStatus.MASTERED.name, nextRevisionDate = DateUtils.dateKeyOffset(7), sortOrder = 0, starterData = true),
            "math_vec" to Chapter(subjectId = "math", subjectName = "Mathematics", title = "Vectors & 3D Geometry", examTags = allTags, estimatedHours = 11.0, masteryStatus = MasteryStatus.LEARNING.name, nextRevisionDate = today, sortOrder = 1, starterData = true),
            "math_diff" to Chapter(subjectId = "math", subjectName = "Mathematics", title = "Differentiation & Applications", examTags = allTags, estimatedHours = 10.0, masteryStatus = MasteryStatus.NEEDS_REVISION.name, nextRevisionDate = today, sortOrder = 2, starterData = true),
            "math_int" to Chapter(subjectId = "math", subjectName = "Mathematics", title = "Indefinite & Definite Integration", examTags = allTags, estimatedHours = 14.0, masteryStatus = MasteryStatus.NOT_STARTED.name, sortOrder = 3, starterData = true),
            "math_de" to Chapter(subjectId = "math", subjectName = "Mathematics", title = "Differential Equations", examTags = allTags, estimatedHours = 7.0, masteryStatus = MasteryStatus.NOT_STARTED.name, sortOrder = 4, starterData = true),
            "math_prob" to Chapter(subjectId = "math", subjectName = "Mathematics", title = "Probability Distributions", examTags = allTags, estimatedHours = 6.5, masteryStatus = MasteryStatus.NOT_STARTED.name, sortOrder = 5, starterData = true)
        )
    }

    fun formulas(): List<Pair<String, Formula>> {
        val today = DateUtils.todayKey()
        return listOf(
            "f_coulomb" to Formula(
                subjectId = "phy", subjectName = "Physics", chapterId = "phy_elec", chapterName = "Electrostatics",
                topic = "Electric Force", title = "Coulomb's Law",
                expression = "F = (1 / 4πε₀) · (|q₁ q₂| / r²)",
                variables = "F: electrostatic force, q₁ & q₂: point charges, r: separation distance, ε₀: vacuum permittivity (8.854 × 10⁻¹² C²/N·m²)",
                units = "Newtons (N)",
                relatedConcepts = "Superposition principle, Electric field intensity, Permittivity of medium (ε = Kε₀)",
                exampleApplication = "Two +2 μC charges 0.3 m apart in vacuum repel with F = 9×10⁹ × (4×10⁻¹²) / 0.09 = 0.4 N.",
                sourceLabel = "Starter Core", nextRevisionDate = today, starterData = true
            ),
            "f_gauss" to Formula(
                subjectId = "phy", subjectName = "Physics", chapterId = "phy_elec", chapterName = "Electrostatics",
                topic = "Electric Flux", title = "Gauss's Law",
                expression = "Φ = ∮ E · dA = q_enclosed / ε₀",
                variables = "Φ: total electric flux, E: electric field, dA: outward area vector, q_enclosed: net enclosed charge",
                units = "N·m²/C (or V·m)",
                relatedConcepts = "Spherical shell field, Infinite wire field E = λ/(2πε₀r), Conducting surface E = σ/ε₀",
                exampleApplication = "Charge q placed at the center of a cube yields total flux q/ε₀, so flux through one face is q/(6ε₀).",
                sourceLabel = "Starter Core", nextRevisionDate = today, starterData = true
            ),
            "f_moment" to Formula(
                subjectId = "phy", subjectName = "Physics", chapterId = "phy_rot", chapterName = "Rotational Dynamics",
                topic = "Moment of Inertia", title = "Parallel Axis Theorem",
                expression = "I = I_cm + M · d²",
                variables = "I: moment of inertia about parallel axis, I_cm: about center-of-mass axis, M: total mass, d: perpendicular distance between axes",
                units = "kg·m²",
                relatedConcepts = "Perpendicular Axis Theorem (I_z = I_x + I_y for planar laminas), Radius of gyration",
                exampleApplication = "For a uniform rod (I_cm = ML²/12) about one end (d = L/2): I = ML²/12 + ML²/4 = ML²/3.",
                sourceLabel = "Starter Core", nextRevisionDate = today, starterData = true
            ),
            "f_ac_imp" to Formula(
                subjectId = "phy", subjectName = "Physics", chapterId = "phy_ac", chapterName = "AC Circuits",
                topic = "Series LCR Circuit", title = "Impedance & Resonance",
                expression = "Z = √[ R² + (X_L − X_C)² ]  |  ω₀ = 1 / √(LC)",
                variables = "Z: impedance, R: resistance, X_L = ωL, X_C = 1/(ωC), ω₀: resonant angular frequency",
                units = "Ohms (Ω), rad/s",
                relatedConcepts = "Phase angle tan φ = (X_L − X_C)/R, Quality factor Q = (1/R)√(L/C)",
                exampleApplication = "At resonance X_L = X_C, so Z = R (minimum) and current reaches maximum V_rms / R.",
                sourceLabel = "Starter Core", nextRevisionDate = "", starterData = true
            ),
            "f_ydse" to Formula(
                subjectId = "phy", subjectName = "Physics", chapterId = "phy_opt", chapterName = "Wave Optics",
                topic = "Interference", title = "YDSE Fringe Width",
                expression = "β = λD / d",
                variables = "β: fringe width, λ: wavelength, D: screen distance, d: slit separation",
                units = "Meters (m)",
                relatedConcepts = "Path difference Δx = d sin θ, Maxima Δx = nλ, Minima Δx = (2n − 1)λ/2",
                exampleApplication = "If the setup is immersed in water (n = 4/3), wavelength becomes λ/n so fringe width drops to 3β/4.",
                sourceLabel = "Starter Core", nextRevisionDate = "", starterData = true
            ),
            "f_nernst" to Formula(
                subjectId = "chem", subjectName = "Chemistry", chapterId = "chem_ec", chapterName = "Electrochemistry",
                topic = "Cell Potential", title = "Nernst Equation (298 K)",
                expression = "E_cell = E°_cell − (0.0591 / n) · log₁₀(Q)",
                variables = "E_cell: cell EMF, E°_cell: standard cell potential, n: moles of electrons transferred, Q: reaction quotient",
                units = "Volts (V)",
                relatedConcepts = "Gibbs energy ΔG° = −nFE°_cell, Equilibrium constant log₁₀K = nE°_cell / 0.0591",
                exampleApplication = "For a Daniell cell at 298 K, Q = [Zn²⁺]/[Cu²⁺] with n = 2.",
                sourceLabel = "Starter Core", nextRevisionDate = today, starterData = true
            ),
            "f_arrhenius" to Formula(
                subjectId = "chem", subjectName = "Chemistry", chapterId = "chem_kin", chapterName = "Chemical Kinetics",
                topic = "Temperature Dependence", title = "Arrhenius Equation",
                expression = "k = A · e^(−E_a / RT)",
                variables = "k: rate constant, A: pre-exponential factor, E_a: activation energy, R: 8.314 J/mol·K, T: Kelvin temperature",
                units = "E_a in J/mol, T in K",
                relatedConcepts = "Two-temperature form: ln(k₂/k₁) = (E_a/R)(1/T₁ − 1/T₂)",
                exampleApplication = "A catalyst lowers E_a, increasing the fraction of molecules with energy ≥ E_a.",
                sourceLabel = "Starter Core", nextRevisionDate = "", starterData = true
            ),
            "f_first_order" to Formula(
                subjectId = "chem", subjectName = "Chemistry", chapterId = "chem_kin", chapterName = "Chemical Kinetics",
                topic = "Integrated Rate Law", title = "First-Order Kinetics",
                expression = "k = (2.303 / t) · log₁₀([A]₀ / [A])  |  t½ = 0.693 / k",
                variables = "k: rate constant, t: time elapsed, [A]₀: initial concentration, [A]: concentration at time t",
                units = "s⁻¹ (for k), s (for t½)",
                relatedConcepts = "Half-life t½ is independent of initial concentration for first-order reactions",
                exampleApplication = "Time for 75% completion equals 2 × t½ because 25% (= 1/4) remains.",
                sourceLabel = "Starter Core", nextRevisionDate = "", starterData = true
            ),
            "f_raoult" to Formula(
                subjectId = "chem", subjectName = "Chemistry", chapterId = "chem_sol", chapterName = "Solutions",
                topic = "Colligative Properties", title = "Elevation in Boiling Point",
                expression = "ΔT_b = i · K_b · m",
                variables = "ΔT_b: boiling point elevation, i: van 't Hoff factor, K_b: ebullioscopic constant, m: molality",
                units = "K (or °C), m in mol/kg",
                relatedConcepts = "Freezing point depression ΔT_f = i K_f m, Osmotic pressure π = iCRT",
                exampleApplication = "For dilute NaCl assuming complete dissociation, i ≈ 2.",
                sourceLabel = "Starter Core", nextRevisionDate = "", starterData = true
            ),
            "f_byparts" to Formula(
                subjectId = "math", subjectName = "Mathematics", chapterId = "math_int", chapterName = "Indefinite & Definite Integration",
                topic = "Integration Techniques", title = "Integration by Parts",
                expression = "∫ u · v dx = u ∫ v dx − ∫ (du/dx · ∫ v dx) dx",
                variables = "u: first function (chosen via LIATE), v: second function chosen for easy integration",
                units = "Dimensionless / context-dependent",
                relatedConcepts = "LIATE order: Logarithmic, Inverse trig, Algebraic, Trigonometric, Exponential",
                exampleApplication = "∫ x eˣ dx = x eˣ − eˣ + C = eˣ(x − 1) + C.",
                sourceLabel = "Starter Core", nextRevisionDate = "", starterData = true
            ),
            "f_king" to Formula(
                subjectId = "math", subjectName = "Mathematics", chapterId = "math_int", chapterName = "Indefinite & Definite Integration",
                topic = "Definite Integral Properties", title = "King's Property",
                expression = "∫ₐᵇ f(x) dx = ∫ₐᵇ f(a + b − x) dx",
                variables = "a, b: limits of integration, f(x): integrable function on [a, b]",
                units = "Dimensionless / area",
                relatedConcepts = "Add I + I to simplify symmetric trigonometric fractions",
                exampleApplication = "∫₀^(π/2) sin x / (sin x + cos x) dx = π/4 directly by adding both forms.",
                sourceLabel = "Starter Core", nextRevisionDate = today, starterData = true
            ),
            "f_skew" to Formula(
                subjectId = "math", subjectName = "Mathematics", chapterId = "math_vec", chapterName = "Vectors & 3D Geometry",
                topic = "Lines in Space", title = "Shortest Distance (Skew Lines)",
                expression = "d = | (a₂ − a₁) · (b₁ × b₂) | / | b₁ × b₂ |",
                variables = "a₁, a₂: position vectors on each line, b₁, b₂: direction vectors of the two skew lines",
                units = "Units of length",
                relatedConcepts = "If d = 0 and lines are non-parallel, the lines are coplanar and intersect",
                exampleApplication = "Compute scalar triple product of (a₂ − a₁), b₁, b₂ divided by |b₁ × b₂|.",
                sourceLabel = "Starter Core", nextRevisionDate = "", starterData = true
            )
        )
    }

    fun flashcards(): List<Pair<String, Flashcard>> {
        val today = DateUtils.todayKey()
        return listOf(
            "fc_1" to Flashcard(
                subjectId = "phy", subjectName = "Physics", chapterName = "Electrostatics",
                cardType = CardType.CONCEPT.name,
                front = "Electric field inside a uniformly charged hollow conducting shell?",
                back = "Zero everywhere inside the cavity (in electrostatic equilibrium). On the outer surface E = σ/ε₀.",
                nextReviewDate = today, starterData = true
            ),
            "fc_2" to Flashcard(
                subjectId = "chem", subjectName = "Chemistry", chapterName = "Electrochemistry",
                cardType = CardType.FORMULA.name,
                front = "Standard relation between ΔG° and E°_cell?",
                back = "ΔG° = −n F E°_cell (where F ≈ 96,485 C/mol). A spontaneous cell has E°_cell > 0 and ΔG° < 0.",
                nextReviewDate = today, starterData = true
            ),
            "fc_3" to Flashcard(
                subjectId = "math", subjectName = "Mathematics", chapterName = "Indefinite & Definite Integration",
                cardType = CardType.FORMULA.name,
                front = "State the standard eˣ[f(x) + f'(x)] integral result.",
                back = "∫ eˣ [f(x) + f'(x)] dx = eˣ · f(x) + C",
                nextReviewDate = today, starterData = true
            ),
            "fc_4" to Flashcard(
                subjectId = "phy", subjectName = "Physics", chapterName = "AC Circuits",
                cardType = CardType.DEFINITION.name,
                front = "What is Power Factor in an AC circuit?",
                back = "cos φ = R / Z = True Power / Apparent Power. At resonance in a series LCR circuit, cos φ = 1.",
                nextReviewDate = DateUtils.dateKeyOffset(1), starterData = true
            )
        )
    }
}
