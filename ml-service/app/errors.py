"""Erreurs métier du service ML, converties en réponses HTTP par main.py."""


class MlServiceError(Exception):
    status_code = 500
    code = "ML_ERROR"

    def __init__(self, message: str):
        super().__init__(message)
        self.message = message


class UnsupportedFormatError(MlServiceError):
    status_code = 415
    code = "UNSUPPORTED_FORMAT"


class FileTooLargeError(MlServiceError):
    status_code = 413
    code = "FILE_TOO_LARGE"


class EmptyDocumentError(MlServiceError):
    """Aucun texte extractible (typiquement un PDF scanné : l'OCR n'est pas dans le MVP)."""

    status_code = 422
    code = "EMPTY_DOCUMENT"


class InvalidInputError(MlServiceError):
    status_code = 422
    code = "INVALID_INPUT"
