package com.backend.recruiterrequest.dto;

import jakarta.validation.constraints.Size;

/** Corps facultatif du refus : le motif est montré au candidat. */
public record RejectRequest(@Size(max = 500) String reason) {}
