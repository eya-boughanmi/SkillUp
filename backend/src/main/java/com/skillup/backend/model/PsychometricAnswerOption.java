package com.skillup.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "psychometric_answer_options")
public class PsychometricAnswerOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private PsychometricQuestion question;

    @Column(nullable = false, length = 200)
    private String label;

    @Column(nullable = false)
    private int score;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;
}
