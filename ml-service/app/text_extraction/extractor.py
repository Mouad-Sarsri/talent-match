"""Étape 1 du pipeline : fichier binaire (PDF / DOCX / TXT) -> texte brut nettoyé."""
import io
import re
from pathlib import PurePath

import pdfplumber
from docx import Document

from app.errors import EmptyDocumentError, FileTooLargeError, UnsupportedFormatError

SUPPORTED_EXTENSIONS = {".pdf", ".docx", ".txt"}
# En dessous de ce nombre de caractères, on considère le document comme vide / scanné
MIN_TEXT_LENGTH = 40


def extract_text(filename: str, content: bytes, max_bytes: int) -> str:
    if len(content) > max_bytes:
        raise FileTooLargeError(
            f"Fichier trop volumineux (max {max_bytes // (1024 * 1024)} Mo)."
        )

    extension = PurePath(filename or "").suffix.lower()
    if extension not in SUPPORTED_EXTENSIONS:
        raise UnsupportedFormatError(
            f"Format '{extension or 'inconnu'}' non supporté. Formats acceptés : PDF, DOCX, TXT."
        )

    if extension == ".pdf":
        raw = _extract_pdf(content)
    elif extension == ".docx":
        raw = _extract_docx(content)
    else:
        raw = _decode_text(content)

    text = clean_text(raw)
    if len(text) < MIN_TEXT_LENGTH:
        raise EmptyDocumentError(
            "Aucun texte exploitable dans ce document. S'il s'agit d'un PDF scanné "
            "(image), l'OCR n'est pas supporté : fournissez un PDF contenant du texte."
        )
    return text


def _extract_pdf(content: bytes) -> str:
    try:
        pages = []
        with pdfplumber.open(io.BytesIO(content)) as pdf:
            for page in pdf.pages:
                pages.append(page.extract_text() or "")
        return "\n".join(pages)
    except Exception as exc:  # pdfplumber/pdfminer lèvent des erreurs variées sur fichiers corrompus
        raise UnsupportedFormatError(f"PDF illisible ou corrompu : {exc}") from exc


def _extract_docx(content: bytes) -> str:
    try:
        doc = Document(io.BytesIO(content))
    except Exception as exc:
        raise UnsupportedFormatError(f"DOCX illisible ou corrompu : {exc}") from exc

    parts = [p.text for p in doc.paragraphs]
    # Les CV utilisent souvent des tableaux pour la mise en page : on les lit aussi
    for table in doc.tables:
        for row in table.rows:
            for cell in row.cells:
                parts.append(cell.text)
    return "\n".join(parts)


def _decode_text(content: bytes) -> str:
    for encoding in ("utf-8", "cp1252", "latin-1"):
        try:
            return content.decode(encoding)
        except UnicodeDecodeError:
            continue
    return content.decode("utf-8", errors="ignore")


def clean_text(raw: str) -> str:
    text = raw.replace("\x00", " ").replace("\r\n", "\n").replace("\r", "\n")
    # Mots coupés en fin de ligne : "dévelop-\npement" -> "développement"
    text = re.sub(r"(\w)-\n(\w)", r"\1\2", text)
    text = text.replace(" ", " ")
    # Marqueurs Markdown littéraux (« **NOM** », « __Titre__ ») présents dans certains DOCX/PDF générés
    text = re.sub(r"\*\*(.+?)\*\*", r"\1", text)
    text = re.sub(r"(?<!\w)__(.+?)__(?!\w)", r"\1", text)
    text = re.sub(r"[ \t]+", " ", text)
    text = re.sub(r" *\n *", "\n", text)
    text = re.sub(r"\n{3,}", "\n\n", text)
    return text.strip()
