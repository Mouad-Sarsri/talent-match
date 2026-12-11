import io

import pytest
from docx import Document

from app.errors import EmptyDocumentError, FileTooLargeError, UnsupportedFormatError
from app.text_extraction.extractor import clean_text, extract_text

MAX = 5 * 1024 * 1024


def test_txt(sample_cv):
    text = extract_text("cv.txt", sample_cv.encode("utf-8"), MAX)
    assert "Spring Boot" in text


def test_txt_cp1252_fallback():
    content = "Développeur expérimenté en Java et Spring Boot depuis plusieurs années".encode("cp1252")
    assert "Développeur" in extract_text("cv.txt", content, MAX)


def test_docx_paragraphs_and_tables():
    doc = Document()
    doc.add_paragraph("Sarah Benali — Développeuse Java et Spring Boot, cinq ans d'expérience")
    table = doc.add_table(rows=1, cols=1)
    table.rows[0].cells[0].text = "Compétences : Docker, PostgreSQL"
    buf = io.BytesIO()
    doc.save(buf)
    text = extract_text("cv.docx", buf.getvalue(), MAX)
    assert "Spring Boot" in text and "PostgreSQL" in text


def test_pdf():
    reportlab = pytest.importorskip("reportlab")
    from reportlab.pdfgen import canvas

    buf = io.BytesIO()
    c = canvas.Canvas(buf)
    c.drawString(72, 750, "Sarah Benali - Developpeuse Java Spring Boot PostgreSQL Docker")
    c.save()
    assert "Spring Boot" in extract_text("cv.pdf", buf.getvalue(), MAX)


def test_unsupported_extension():
    with pytest.raises(UnsupportedFormatError):
        extract_text("cv.exe", b"x" * 100, MAX)


def test_corrupted_pdf():
    with pytest.raises(UnsupportedFormatError):
        extract_text("cv.pdf", b"not a pdf at all", MAX)


def test_too_large():
    with pytest.raises(FileTooLargeError):
        extract_text("cv.txt", b"a" * 200, 100)


def test_empty_or_scanned_document():
    with pytest.raises(EmptyDocumentError):
        extract_text("cv.txt", b"   \n  ", MAX)


def test_clean_text_rejoins_hyphenated_words():
    assert clean_text("dévelop-\npement   web") == "développement web"
