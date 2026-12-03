package com.tnbank.mobile.domain.model;

public final class KycSubmission {
    private final String id;
    private final String ownerId;
    private final String customerId;
    private final String status;
    private final String submittedAt;
    private final String reviewedAt;
    private final String rejectionReason;
    private final String source;
    private final boolean imageAvailable;
    private final boolean documentFrontAvailable;
    private final boolean documentBackAvailable;
    private final boolean faceTemplateAvailable;

    public KycSubmission(String id, String ownerId, String customerId, String status,
                         String submittedAt, String reviewedAt, String rejectionReason,
                         String source, boolean imageAvailable,
                         boolean documentFrontAvailable, boolean documentBackAvailable,
                         boolean faceTemplateAvailable) {
        this.id = safe(id);
        this.ownerId = safe(ownerId);
        this.customerId = safe(customerId);
        this.status = safe(status);
        this.submittedAt = safe(submittedAt);
        this.reviewedAt = safe(reviewedAt);
        this.rejectionReason = safe(rejectionReason);
        this.source = safe(source);
        this.imageAvailable = imageAvailable;
        this.documentFrontAvailable = documentFrontAvailable;
        this.documentBackAvailable = documentBackAvailable;
        this.faceTemplateAvailable = faceTemplateAvailable;
    }

    public String getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public String getCustomerId() { return customerId; }
    public String getStatus() { return status; }
    public String getSubmittedAt() { return submittedAt; }
    public String getReviewedAt() { return reviewedAt; }
    public String getRejectionReason() { return rejectionReason; }
    public String getSource() { return source; }
    public boolean isImageAvailable() { return imageAvailable; }
    public boolean isDocumentFrontAvailable() { return documentFrontAvailable; }
    public boolean isDocumentBackAvailable() { return documentBackAvailable; }
    public boolean isFaceTemplateAvailable() { return faceTemplateAvailable; }

    private static String safe(String value) { return value == null ? "" : value; }
}
