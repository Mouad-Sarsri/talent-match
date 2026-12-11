"""POST /ml/parse-cv : fichier CV -> données structurées + embedding."""
import re

from fastapi import APIRouter, File, Form, Query, UploadFile

from app.config import get_settings
from app.embedding.encoder import get_encoder
from app.errors import InvalidInputError
from app.nlp.entity_extractor import get_entity_extractor
from app.nlp.experience import estimate_years
from app.nlp.open_skills import extract_listed_skills
from app.nlp.sections import split_sections
from app.nlp.skill_extractor import DetectedSkill, get_skill_extractor
from app.nlp.structured import extract_educations, extract_educations_by_content, extract_experiences
from app.schemas import EducationOut, ExperienceOut, ParsedCV, SkillOut
from app.text_extraction.extractor import extract_text

router = APIRouter(tags=["cv"])


# `def` (et non `async def`) : le travail est CPU-bound, FastAPI l'exécute dans un
# thread pool et n'écroule pas l'event loop pendant le parsing/l'inférence.
@router.post("/parse-cv", response_model=ParsedCV)
def parse_cv(
    file: UploadFile = File(...),
    include_embedding: bool = Query(True, description="Calculer aussi l'embedding du CV"),
    extra_skills: str = Form(
        "", description="Vocabulaire complémentaire, un nom par ligne (ex. compétences des offres publiées)"
    ),
) -> ParsedCV:
    settings = get_settings()
    # +1 octet lu : permet de détecter un dépassement sans charger un fichier géant
    content = file.file.read(settings.max_upload_bytes + 1)

    text = extract_text(file.filename or "", content, settings.max_upload_bytes)

    entities = get_entity_extractor().extract(text)
    sections = split_sections(text)
    skills = _detect_skills(text, sections.get("skills"), extra_skills.splitlines())
    years = estimate_years(text, sections)
    experiences = extract_experiences(sections.get("experience"))
    educations = extract_educations(sections.get("education"))
    educations_from_content = False
    if not educations:
        # Titre de section non reconnu (ou section vide) : on cherche les formations dans le contenu
        educations = extract_educations_by_content(
            text, [sections.get("experience"), sections.get("projects")]
        )
        educations_from_content = bool(educations)

    warnings: list[str] = []
    if not skills:
        warnings.append("Aucune compétence détectée : à saisir manuellement.")
    if "experience" not in sections:
        warnings.append("Section « Expérience » non identifiée : estimation d'expérience approximative.")
    if "experience" in sections and not experiences:
        warnings.append("Aucune expérience structurée détectée : à saisir manuellement.")
    if educations_from_content:
        warnings.append(
            "Section « Formation » non identifiée : formations déduites du contenu, à vérifier."
            if "education" not in sections
            else "Section « Formation » illisible : formations déduites du contenu, à vérifier."
        )
    elif not educations:
        warnings.append("Aucune formation détectée : à saisir manuellement.")
    if not entities.email:
        warnings.append("Adresse e-mail non détectée.")

    embedding, model_name = None, None
    if include_embedding:
        try:
            encoder = get_encoder()
            embedding, model_name = encoder.embed(text), encoder.name
        except InvalidInputError as exc:
            warnings.append(exc.message)

    return ParsedCV(
        full_name=entities.full_name,
        email=entities.email,
        phone=entities.phone,
        linkedin_url=entities.linkedin_url,
        github_url=entities.github_url,
        education_level=entities.education_level,
        languages=entities.languages,
        years_experience=years,
        skills=[SkillOut(name=s.name, category=s.category, mentions=s.mentions, known=s.known) for s in skills],
        experiences=[ExperienceOut(**vars(e)) for e in experiences],
        educations=[EducationOut(**vars(e)) for e in educations],
        sections_found=[s for s in sections if s != "header"],
        raw_text=text,
        embedding=embedding,
        embedding_model=model_name,
        warnings=warnings,
    )


def _detect_skills(text: str, skills_section: str | None, extra: list[str]) -> list[DetectedSkill]:
    """Référentiel (+ vocabulaire fourni) sur tout le texte, puis compétences libres de la section dédiée."""
    extractor = get_skill_extractor()
    found = extractor.extract(text, extra)
    taken = {s.name.lower() for s in found}
    for name in extract_listed_skills(skills_section):
        canonical = extractor.canonicalize(name)
        if canonical.lower() in taken or name.lower() in taken:
            continue
        taken.add(name.lower())
        mentions = max(1, len(re.findall(rf"(?<!\w){re.escape(name)}(?!\w)", text, flags=re.IGNORECASE)))
        found.append(DetectedSkill(name=name, category="other", mentions=mentions, known=False))
    return sorted(found, key=lambda s: (-s.mentions, s.name.lower()))
