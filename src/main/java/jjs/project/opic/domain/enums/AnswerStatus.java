package jjs.project.opic.domain.enums;

public enum AnswerStatus {
    UPLOADED,
    ANALYZING,
    DONE,
    FAILED;

    public boolean isPending() {
        return this == UPLOADED || this == ANALYZING;
    }
}
