package com.skillup.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "psychometric_dimensions")
public class PsychometricDimension {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_id", nullable = false)
    private PsychometricTest test;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "low_label", length = 100)
    private String lowLabel;

    @Column(name = "high_label", length = 100)
    private String highLabel;

    @Column(name = "high_text", columnDefinition = "TEXT")
    private String highText;

    @Column(name = "low_text", columnDefinition = "TEXT")
    private String lowText;

    @Column(name = "environment_high", length = 300)
    private String environmentHigh;

    @Column(name = "environment_low", length = 300)
    private String environmentLow;

    @Column(name = "development_tip", columnDefinition = "TEXT")
    private String developmentTip;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
