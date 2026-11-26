-- =====================================================================
--  SkillUp — Migration V002 : plateforme complète
--  ADDITIVE ONLY : aucune table supprimée, aucune donnée effacée.
--  - Nouvelles tables : expériences, formations, langues, notifications,
--    historique des statuts, GitHub, Digital Skill Passport, partages,
--    dimensions / options de l'auto-évaluation comportementale.
--  - Nouvelles colonnes (ajout conditionnel, compatible MySQL 8 et MariaDB).
--  - Données de référence (dictionnaire de compétences, questionnaire).
--  Appliquée une seule fois par DatabaseMigrator (table schema_migrations).
-- =====================================================================

-- ---------------------------------------------------------------------
-- Colonnes ajoutées aux tables existantes
-- ---------------------------------------------------------------------

-- skills : catégorie + synonymes pour la détection ATS / GitHub
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE skills ADD COLUMN category VARCHAR(40) NULL COMMENT ''LANGUAGE | FRAMEWORK | DATABASE | TOOL | CLOUD | SOFT | OTHER''', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'skills' AND COLUMN_NAME = 'category');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE skills ADD COLUMN aliases VARCHAR(500) NULL COMMENT ''Synonymes séparés par des virgules (détection ATS)''', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'skills' AND COLUMN_NAME = 'aliases');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- job_offers : critères structurés utilisés par l'ATS
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE job_offers ADD COLUMN requirements TEXT NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_offers' AND COLUMN_NAME = 'requirements');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE job_offers ADD COLUMN min_years_experience INT NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_offers' AND COLUMN_NAME = 'min_years_experience');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE job_offers ADD COLUMN education_level VARCHAR(30) NULL COMMENT ''Niveau minimum souhaité (même valeurs que candidate_profiles)''', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_offers' AND COLUMN_NAME = 'education_level');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- cvs : archivage (un CV utilisé par une candidature n'est jamais effacé)
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE cvs ADD COLUMN is_archived BOOLEAN NOT NULL DEFAULT 0', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'cvs' AND COLUMN_NAME = 'is_archived');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- cv_analyses : informations structurées extraites (JSON)
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE cv_analyses ADD COLUMN extracted_data LONGTEXT NULL COMMENT ''JSON : contacts, sections, formations, expériences, années''', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'cv_analyses' AND COLUMN_NAME = 'extracted_data');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE cv_analyses ADD COLUMN page_count INT NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'cv_analyses' AND COLUMN_NAME = 'page_count');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- job_matches : rapport explicable (ATS) + score GitHub séparé
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE job_matches ADD COLUMN ats_breakdown LONGTEXT NULL COMMENT ''JSON : critères, poids, explications''', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_matches' AND COLUMN_NAME = 'ats_breakdown');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE job_matches ADD COLUMN matched_skills LONGTEXT NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_matches' AND COLUMN_NAME = 'matched_skills');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE job_matches ADD COLUMN missing_skills LONGTEXT NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_matches' AND COLUMN_NAME = 'missing_skills');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE job_matches ADD COLUMN github_match_score DECIMAL(5,2) NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_matches' AND COLUMN_NAME = 'github_match_score');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE job_matches ADD COLUMN github_breakdown LONGTEXT NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_matches' AND COLUMN_NAME = 'github_breakdown');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- psychometric_questions : activation + score inversé
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE psychometric_questions ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT 1', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'psychometric_questions' AND COLUMN_NAME = 'is_active');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE psychometric_questions ADD COLUMN reverse_scored BOOLEAN NOT NULL DEFAULT 0', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'psychometric_questions' AND COLUMN_NAME = 'reverse_scored');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- psychometric_results : tentative en cours / terminée + consentement
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE psychometric_results ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT ''COMPLETED'' COMMENT ''IN_PROGRESS | COMPLETED''', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'psychometric_results' AND COLUMN_NAME = 'status');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE psychometric_results ADD COLUMN consent_given_at DATETIME NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'psychometric_results' AND COLUMN_NAME = 'consent_given_at');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE psychometric_results ADD COLUMN started_at DATETIME NULL', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'psychometric_results' AND COLUMN_NAME = 'started_at');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE psychometric_results ADD COLUMN current_index INT NOT NULL DEFAULT 0', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'psychometric_results' AND COLUMN_NAME = 'current_index');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE psychometric_results ADD COLUMN report LONGTEXT NULL COMMENT ''JSON : forces, environnements, suggestions''', 'DO 0') FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'psychometric_results' AND COLUMN_NAME = 'report');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
-- completed_at devient NULL tant que la tentative n'est pas terminée (valeurs existantes conservées)
ALTER TABLE psychometric_results MODIFY completed_at DATETIME NULL DEFAULT NULL;

-- ---------------------------------------------------------------------
-- Profil candidat : expériences, formations, langues
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS candidate_experiences (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    candidate_profile_id  BIGINT       NOT NULL,
    job_title             VARCHAR(150) NOT NULL,
    company_name          VARCHAR(150) NOT NULL,
    location              VARCHAR(150) NULL,
    start_date            DATE         NOT NULL,
    end_date              DATE         NULL,
    is_current            BOOLEAN      NOT NULL DEFAULT 0,
    description           TEXT         NULL,
    created_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_cand_exp_candidate FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    CONSTRAINT chk_cand_exp_dates CHECK (end_date IS NULL OR end_date >= start_date),
    INDEX idx_cand_exp_candidate (candidate_profile_id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS candidate_educations (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    candidate_profile_id  BIGINT       NOT NULL,
    degree                VARCHAR(150) NOT NULL,
    institution           VARCHAR(200) NOT NULL,
    field_of_study        VARCHAR(150) NULL,
    start_date            DATE         NULL,
    end_date              DATE         NULL,
    description           TEXT         NULL,
    created_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_cand_edu_candidate FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    CONSTRAINT chk_cand_edu_dates CHECK (end_date IS NULL OR start_date IS NULL OR end_date >= start_date),
    INDEX idx_cand_edu_candidate (candidate_profile_id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS candidate_languages (
    id                    BIGINT      NOT NULL AUTO_INCREMENT,
    candidate_profile_id  BIGINT      NOT NULL,
    name                  VARCHAR(60) NOT NULL,
    level                 VARCHAR(20) NOT NULL COMMENT 'BASIC | CONVERSATIONAL | PROFESSIONAL | FLUENT | NATIVE',
    created_at            DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_cand_lang UNIQUE (candidate_profile_id, name),
    CONSTRAINT fk_cand_lang_candidate FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    CONSTRAINT chk_cand_lang_level CHECK (level IN ('BASIC', 'CONVERSATIONAL', 'PROFESSIONAL', 'FLUENT', 'NATIVE'))
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- Notifications + historique des statuts de candidature
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS notifications (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    user_id     BIGINT        NOT NULL,
    type        VARCHAR(40)   NOT NULL,
    title       VARCHAR(200)  NOT NULL,
    message     VARCHAR(1000) NULL,
    link        VARCHAR(300)  NULL,
    is_read     BOOLEAN       NOT NULL DEFAULT 0,
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_notifications_user (user_id, is_read, created_at)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS application_status_history (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    application_id      BIGINT       NOT NULL,
    from_status         VARCHAR(20)  NULL,
    to_status           VARCHAR(20)  NOT NULL,
    changed_by_user_id  BIGINT       NULL,
    note                VARCHAR(500) NULL,
    changed_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_app_hist_application FOREIGN KEY (application_id) REFERENCES applications (id) ON DELETE CASCADE,
    CONSTRAINT fk_app_hist_user FOREIGN KEY (changed_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_app_hist_application (application_id, changed_at)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- GitHub + Digital Skill Passport
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS github_profiles (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    candidate_profile_id  BIGINT       NOT NULL,
    username              VARCHAR(100) NOT NULL,
    github_user_id        BIGINT       NULL,
    display_name          VARCHAR(200) NULL,
    avatar_url            VARCHAR(500) NULL,
    html_url              VARCHAR(500) NULL,
    bio                   VARCHAR(1000) NULL,
    location              VARCHAR(200) NULL,
    blog                  VARCHAR(500) NULL,
    public_repos          INT          NOT NULL DEFAULT 0,
    followers             INT          NOT NULL DEFAULT 0,
    following             INT          NOT NULL DEFAULT 0,
    account_created_at    DATETIME     NULL,
    sync_status           VARCHAR(20)  NOT NULL DEFAULT 'NEVER' COMMENT 'NEVER | OK | PARTIAL | FAILED',
    sync_message          VARCHAR(500) NULL,
    last_synced_at        DATETIME     NULL,
    created_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_github_profiles_candidate UNIQUE (candidate_profile_id),
    CONSTRAINT fk_github_profiles_candidate FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    INDEX idx_github_profiles_username (username)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS github_repositories (
    id                     BIGINT        NOT NULL AUTO_INCREMENT,
    github_profile_id      BIGINT        NOT NULL,
    github_repo_id         BIGINT        NOT NULL,
    name                   VARCHAR(200)  NOT NULL,
    full_name              VARCHAR(300)  NOT NULL,
    description            VARCHAR(1000) NULL,
    html_url               VARCHAR(500)  NOT NULL,
    homepage               VARCHAR(500)  NULL,
    primary_language       VARCHAR(60)   NULL,
    languages              LONGTEXT      NULL COMMENT 'JSON {langage: octets}',
    topics                 LONGTEXT      NULL COMMENT 'JSON [topics]',
    detected_technologies  LONGTEXT      NULL COMMENT 'JSON [{name, source}]',
    stars                  INT           NOT NULL DEFAULT 0,
    forks                  INT           NOT NULL DEFAULT 0,
    is_fork                BOOLEAN       NOT NULL DEFAULT 0,
    is_archived            BOOLEAN       NOT NULL DEFAULT 0,
    has_readme             BOOLEAN       NOT NULL DEFAULT 0,
    readme_excerpt         VARCHAR(1000) NULL,
    size_kb                INT           NOT NULL DEFAULT 0,
    deep_analyzed          BOOLEAN       NOT NULL DEFAULT 0,
    repo_created_at        DATETIME      NULL,
    repo_updated_at        DATETIME      NULL,
    repo_pushed_at         DATETIME      NULL,
    created_at             DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at             DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_github_repos UNIQUE (github_profile_id, github_repo_id),
    CONSTRAINT fk_github_repos_profile FOREIGN KEY (github_profile_id) REFERENCES github_profiles (id) ON DELETE CASCADE,
    INDEX idx_github_repos_pushed (github_profile_id, repo_pushed_at)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS skill_passports (
    id                    BIGINT      NOT NULL AUTO_INCREMENT,
    candidate_profile_id  BIGINT      NOT NULL,
    share_token           VARCHAR(64) NOT NULL,
    sharing_enabled       BOOLEAN     NOT NULL DEFAULT 0 COMMENT 'Interrupteur général : si 0, aucun recruteur ne voit le passeport',
    public_link_enabled   BOOLEAN     NOT NULL DEFAULT 0 COMMENT 'Lien partageable (lecture seule)',
    share_github_stats    BOOLEAN     NOT NULL DEFAULT 1,
    share_repositories    BOOLEAN     NOT NULL DEFAULT 1,
    summary               LONGTEXT    NULL COMMENT 'JSON : indicateurs d''activité, langages principaux',
    generated_at          DATETIME    NULL,
    created_at            DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_skill_passports_candidate UNIQUE (candidate_profile_id),
    CONSTRAINT uq_skill_passports_token UNIQUE (share_token),
    CONSTRAINT fk_skill_passports_candidate FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles (id) ON DELETE CASCADE
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS passport_skills (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    passport_id       BIGINT       NOT NULL,
    skill_id          BIGINT       NULL COMMENT 'Lien vers le référentiel si la compétence y existe',
    name              VARCHAR(100) NOT NULL,
    category          VARCHAR(40)  NOT NULL,
    evidence_level    VARCHAR(30)  NOT NULL COMMENT 'DETECTED | MULTIPLE_PROJECTS | STRONG_EVIDENCE',
    confidence        DECIMAL(5,2) NOT NULL,
    project_count     INT          NOT NULL DEFAULT 0,
    last_used_at      DATETIME     NULL,
    evidence          LONGTEXT     NULL COMMENT 'JSON [{repo, url, sources[]}]',
    PRIMARY KEY (id),
    CONSTRAINT uq_passport_skills UNIQUE (passport_id, name),
    CONSTRAINT fk_passport_skills_passport FOREIGN KEY (passport_id) REFERENCES skill_passports (id) ON DELETE CASCADE,
    CONSTRAINT fk_passport_skills_skill FOREIGN KEY (skill_id) REFERENCES skills (id) ON DELETE SET NULL,
    CONSTRAINT chk_passport_skills_conf CHECK (confidence BETWEEN 0 AND 100)
) ENGINE = InnoDB;

-- Autorisations données par le candidat à une entreprise (passeport / résultats)
CREATE TABLE IF NOT EXISTS sharing_permissions (
    id                    BIGINT      NOT NULL AUTO_INCREMENT,
    candidate_profile_id  BIGINT      NOT NULL,
    company_id            BIGINT      NOT NULL,
    resource_type         VARCHAR(20) NOT NULL COMMENT 'PASSPORT | ASSESSMENT',
    granted_at            DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at            DATETIME    NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_sharing UNIQUE (candidate_profile_id, company_id, resource_type),
    CONSTRAINT fk_sharing_candidate FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    CONSTRAINT fk_sharing_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE,
    CONSTRAINT chk_sharing_type CHECK (resource_type IN ('PASSPORT', 'ASSESSMENT')),
    INDEX idx_sharing_company (company_id, resource_type)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- Auto-évaluation comportementale : dimensions + options de réponse
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS psychometric_dimensions (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    test_id           BIGINT       NOT NULL,
    code              VARCHAR(50)  NOT NULL,
    name              VARCHAR(100) NOT NULL,
    description       TEXT         NULL,
    low_label         VARCHAR(100) NULL COMMENT 'Pôle bas du spectre (jamais négatif)',
    high_label        VARCHAR(100) NULL COMMENT 'Pôle haut du spectre',
    high_text         TEXT         NULL,
    low_text          TEXT         NULL,
    environment_high  VARCHAR(300) NULL,
    environment_low   VARCHAR(300) NULL,
    development_tip   TEXT         NULL,
    display_order     INT          NOT NULL DEFAULT 0,
    is_active         BOOLEAN      NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    CONSTRAINT uq_psy_dimensions UNIQUE (test_id, code),
    CONSTRAINT fk_psy_dimensions_test FOREIGN KEY (test_id) REFERENCES psychometric_tests (id) ON DELETE CASCADE
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS psychometric_answer_options (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    question_id    BIGINT       NOT NULL,
    label          VARCHAR(200) NOT NULL,
    score          INT          NOT NULL COMMENT '1 à 5',
    display_order  INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_psy_options_question FOREIGN KEY (question_id) REFERENCES psychometric_questions (id) ON DELETE CASCADE,
    CONSTRAINT chk_psy_options_score CHECK (score BETWEEN 1 AND 5),
    INDEX idx_psy_options_question (question_id, display_order)
) ENGINE = InnoDB;

-- =====================================================================
-- DONNÉES DE RÉFÉRENCE
-- =====================================================================

-- Dictionnaire de compétences (INSERT IGNORE : les compétences existantes sont conservées)
INSERT IGNORE INTO skills (name, category, aliases) VALUES
 ('Java','LANGUAGE','java,jdk,java se,java ee,jakarta ee'),
 ('Python','LANGUAGE','python,python3'),
 ('JavaScript','LANGUAGE','javascript,js,ecmascript,es6'),
 ('TypeScript','LANGUAGE','typescript,ts'),
 ('PHP','LANGUAGE','php'),
 ('Dart','LANGUAGE','dart'),
 ('C','LANGUAGE','langage c,c language,ansi c'),
 ('C++','LANGUAGE','c++,cpp'),
 ('C#','LANGUAGE','c#,csharp,c sharp'),
 ('Go','LANGUAGE','golang,go lang'),
 ('Kotlin','LANGUAGE','kotlin'),
 ('Swift','LANGUAGE','swift'),
 ('Ruby','LANGUAGE','ruby'),
 ('Rust','LANGUAGE','rust'),
 ('R','LANGUAGE','langage r,r language,rstudio'),
 ('HTML','LANGUAGE','html,html5'),
 ('CSS','LANGUAGE','css,css3,scss,sass'),
 ('SQL','LANGUAGE','sql,pl/sql,t-sql'),
 ('React','FRAMEWORK','react,reactjs,react.js'),
 ('Angular','FRAMEWORK','angular,angularjs'),
 ('Vue.js','FRAMEWORK','vue,vuejs,vue.js'),
 ('Next.js','FRAMEWORK','next.js,nextjs'),
 ('Node.js','FRAMEWORK','node,nodejs,node.js'),
 ('Express','FRAMEWORK','express,expressjs,express.js'),
 ('Spring Boot','FRAMEWORK','spring boot,spring-boot,springboot,spring framework,spring'),
 ('Hibernate','FRAMEWORK','hibernate,jpa'),
 ('Laravel','FRAMEWORK','laravel'),
 ('Symfony','FRAMEWORK','symfony'),
 ('Django','FRAMEWORK','django'),
 ('Flask','FRAMEWORK','flask'),
 ('FastAPI','FRAMEWORK','fastapi'),
 ('Flutter','FRAMEWORK','flutter'),
 ('React Native','FRAMEWORK','react native,react-native'),
 ('.NET','FRAMEWORK','.net,dotnet,asp.net'),
 ('Tailwind CSS','FRAMEWORK','tailwind,tailwindcss,tailwind css'),
 ('Bootstrap','FRAMEWORK','bootstrap'),
 ('TensorFlow','FRAMEWORK','tensorflow'),
 ('PyTorch','FRAMEWORK','pytorch'),
 ('Pandas','FRAMEWORK','pandas'),
 ('Scikit-learn','FRAMEWORK','scikit-learn,sklearn'),
 ('MySQL','DATABASE','mysql,mariadb'),
 ('PostgreSQL','DATABASE','postgresql,postgres'),
 ('MongoDB','DATABASE','mongodb,mongo,mongoose'),
 ('Oracle','DATABASE','oracle,oracle db'),
 ('Redis','DATABASE','redis'),
 ('Firebase','DATABASE','firebase,firestore'),
 ('SQLite','DATABASE','sqlite'),
 ('Docker','TOOL','docker,dockerfile,docker-compose,docker compose'),
 ('Kubernetes','TOOL','kubernetes,k8s'),
 ('Git','TOOL','git,github,gitlab'),
 ('Linux','TOOL','linux,ubuntu,debian,bash'),
 ('REST API','TOOL','rest api,restful,rest,api rest'),
 ('GraphQL','TOOL','graphql'),
 ('Figma','TOOL','figma'),
 ('Jira','TOOL','jira'),
 ('CI/CD','TOOL','ci/cd,github actions,gitlab ci,jenkins'),
 ('Maven','TOOL','maven'),
 ('AWS','CLOUD','aws,amazon web services'),
 ('Azure','CLOUD','azure,microsoft azure'),
 ('Google Cloud','CLOUD','gcp,google cloud'),
 ('Machine Learning','OTHER','machine learning,apprentissage automatique,ml'),
 ('UI/UX Design','OTHER','ui/ux,ux design,ui design,user experience'),
 ('Agile / Scrum','SOFT','agile,scrum,kanban'),
 ('Communication','SOFT','communication'),
 ('Teamwork','SOFT','teamwork,travail en équipe,team player'),
 ('Problem Solving','SOFT','problem solving,résolution de problèmes');

-- Complète catégorie + synonymes des compétences déjà présentes (sans écraser)
UPDATE skills SET category = 'FRAMEWORK', aliases = COALESCE(aliases, 'tailwind,tailwindcss') WHERE name = 'Tailwind CSS' AND category IS NULL;
UPDATE skills SET category = 'LANGUAGE'  WHERE name IN ('Java','Python','JavaScript','TypeScript','PHP','SQL','HTML','CSS') AND category IS NULL;
UPDATE skills SET category = 'FRAMEWORK' WHERE name IN ('React','Angular','Spring Boot','Node.js','Laravel','Flutter','Django') AND category IS NULL;
UPDATE skills SET category = 'DATABASE'  WHERE name IN ('MySQL','PostgreSQL','MongoDB') AND category IS NULL;
UPDATE skills SET category = 'TOOL'      WHERE name IN ('Docker','Git','Figma','Kubernetes') AND category IS NULL;
UPDATE skills SET category = 'OTHER'     WHERE category IS NULL;

-- ---------------------------------------------------------------------
-- Questionnaire par défaut (non clinique, auto-déclaratif)
-- ---------------------------------------------------------------------
INSERT INTO psychometric_tests (title, description, is_active)
SELECT 'SkillUp Professional Working Styles',
       'A short, non-clinical self-assessment of your professional working preferences. There are no right or wrong answers. It is not a psychological test and is never used to rank or reject candidates.',
       1
WHERE NOT EXISTS (SELECT 1 FROM psychometric_tests WHERE title = 'SkillUp Professional Working Styles');

SET @test_id = (SELECT id FROM psychometric_tests WHERE title = 'SkillUp Professional Working Styles' LIMIT 1);

INSERT IGNORE INTO psychometric_dimensions
 (test_id, code, name, description, low_label, high_label, high_text, low_text, environment_high, environment_low, development_tip, display_order) VALUES
 (@test_id,'TEAMWORK','Teamwork','How much you enjoy achieving goals together with a team.','Prefers focused solo work','Energised by team goals',
  'You report that working towards shared goals motivates you and that you readily support teammates.',
  'You report that you do your best work with clear individual ownership and focused time.',
  'Cross-functional squads with shared objectives','Roles with clear individual ownership',
  'Try volunteering for one small shared deliverable to practise co-ownership in a low-risk setting.',1),
 (@test_id,'COMMUNICATION','Communication','How you prefer to share ideas and information.','Prefers written, considered exchanges','Comfortable speaking up and presenting',
  'You report being comfortable expressing ideas aloud, presenting and starting conversations.',
  'You report preferring to think things through and to communicate in a considered, often written way.',
  'Client-facing or highly collaborative roles','Async-friendly teams with good documentation culture',
  'Practise summarising a topic in three sentences before meetings; it helps both written and spoken delivery.',2),
 (@test_id,'ORGANIZATION','Organization','How you structure your tasks and workspace.','Flexible and spontaneous','Structured and methodical',
  'You report liking clear plans, checklists and well-organised work.',
  'You report preferring to keep things open and to organise as you go.',
  'Process-driven environments with clear methods','Fast-moving teams where plans change often',
  'A simple weekly task board (to do / doing / done) can bring structure without losing flexibility.',3),
 (@test_id,'TIME_MANAGEMENT','Time management','How you plan your time and handle deadlines.','Works in bursts close to deadlines','Plans ahead and paces work',
  'You report planning ahead, estimating effort and keeping a steady pace towards deadlines.',
  'You report working best with a sense of urgency, often in focused bursts.',
  'Roles with long-term planning and milestones','Roles with short cycles and quick turnarounds',
  'Breaking work into small, dated steps can make deadlines feel lighter and more predictable.',4),
 (@test_id,'ADAPTABILITY','Adaptability','How you respond to change and uncertainty.','Values stability and continuity','Embraces change and novelty',
  'You report being comfortable with change, new tools and shifting priorities.',
  'You report valuing stability, predictable routines and well-understood tools.',
  'Start-ups and innovation teams','Established teams with stable processes',
  'When change happens, list what stays the same; it makes the new part easier to approach.',5),
 (@test_id,'PROBLEM_SOLVING','Problem-solving','How you approach complex problems.','Prefers proven, practical solutions','Enjoys analysing complex problems',
  'You report enjoying breaking down complex problems and exploring different solutions.',
  'You report preferring practical, proven approaches that get results quickly.',
  'Research, architecture or analytical roles','Delivery-focused roles with clear solutions',
  'Try writing down two alternative solutions before choosing one; it broadens your options quickly.',6),
 (@test_id,'AUTONOMY','Autonomy','How much independence you want in your work.','Appreciates guidance and frequent feedback','Prefers high independence',
  'You report liking to make your own decisions and to manage your work independently.',
  'You report appreciating clear guidance, regular check-ins and frequent feedback.',
  'Remote or self-directed roles with broad ownership','Mentored roles with regular feedback loops',
  'Agree on check-in moments with your manager; it balances independence and support.',7),
 (@test_id,'COLLABORATION','Collaboration preferences','How you like to collaborate day to day.','Prefers async collaboration','Prefers live, real-time collaboration',
  'You report enjoying real-time collaboration such as pair work, workshops and quick calls.',
  'You report preferring asynchronous collaboration through messages, tickets and documents.',
  'Co-located or highly synchronous teams','Distributed, async-first teams',
  'Try mixing modes: one live session to align, then async work to execute.',8),
 (@test_id,'WORKING_STYLE','Working style','Whether you prefer depth or variety in your tasks.','Prefers deep focus on one topic','Prefers variety and multitasking',
  'You report enjoying variety and juggling several topics at once.',
  'You report preferring deep, uninterrupted focus on one topic at a time.',
  'Generalist roles with varied responsibilities','Specialist roles with deep-focus work',
  'Protecting a daily focus block (or a daily variety slot) helps you work in your preferred style.',9),
 (@test_id,'MOTIVATION','Professional motivation','What drives you at work.','Driven by stability and recognition','Driven by learning and growth',
  'You report being strongly motivated by learning, growth and new challenges.',
  'You report being motivated by stability, recognition and seeing concrete results.',
  'Learning-oriented organisations with growth paths','Organisations offering stability and clear recognition',
  'Set one small learning or recognition goal per quarter to keep motivation visible.',10);

-- 30 affirmations (3 par dimension), dont certaines à score inversé
INSERT INTO psychometric_questions (test_id, question_text, dimension, display_order, is_active, reverse_scored)
SELECT @test_id, q.txt, q.dim, q.ord, 1, q.rev FROM (
  SELECT 'I enjoy working towards goals that the whole team shares.' AS txt, 'TEAMWORK' AS dim, 1 AS ord, 0 AS rev UNION ALL
  SELECT 'I readily offer help to colleagues even when it is not my task.', 'TEAMWORK', 2, 0 UNION ALL
  SELECT 'I usually prefer to complete tasks entirely on my own.', 'TEAMWORK', 3, 1 UNION ALL
  SELECT 'I feel comfortable presenting my ideas to a group.', 'COMMUNICATION', 4, 0 UNION ALL
  SELECT 'I often start conversations to clarify expectations.', 'COMMUNICATION', 5, 0 UNION ALL
  SELECT 'I would rather write a message than explain something in a meeting.', 'COMMUNICATION', 6, 1 UNION ALL
  SELECT 'I like to plan my tasks before I start working.', 'ORGANIZATION', 7, 0 UNION ALL
  SELECT 'I keep my files and notes well organised.', 'ORGANIZATION', 8, 0 UNION ALL
  SELECT 'I prefer to figure things out as I go rather than follow a plan.', 'ORGANIZATION', 9, 1 UNION ALL
  SELECT 'I usually finish my work well before the deadline.', 'TIME_MANAGEMENT', 10, 0 UNION ALL
  SELECT 'I estimate how long tasks will take before committing to them.', 'TIME_MANAGEMENT', 11, 0 UNION ALL
  SELECT 'I often do my best work at the last minute.', 'TIME_MANAGEMENT', 12, 1 UNION ALL
  SELECT 'I enjoy learning new tools and ways of working.', 'ADAPTABILITY', 13, 0 UNION ALL
  SELECT 'When priorities change suddenly, I adjust quickly.', 'ADAPTABILITY', 14, 0 UNION ALL
  SELECT 'I prefer routines that stay the same over time.', 'ADAPTABILITY', 15, 1 UNION ALL
  SELECT 'I enjoy breaking a complex problem into smaller parts.', 'PROBLEM_SOLVING', 16, 0 UNION ALL
  SELECT 'I like to compare several possible solutions before deciding.', 'PROBLEM_SOLVING', 17, 0 UNION ALL
  SELECT 'I prefer applying a known solution rather than exploring new ones.', 'PROBLEM_SOLVING', 18, 1 UNION ALL
  SELECT 'I like making decisions about how to organise my own work.', 'AUTONOMY', 19, 0 UNION ALL
  SELECT 'I am comfortable moving forward without frequent check-ins.', 'AUTONOMY', 20, 0 UNION ALL
  SELECT 'I work best with detailed instructions from my manager.', 'AUTONOMY', 21, 1 UNION ALL
  SELECT 'I enjoy pair work or live workshops with colleagues.', 'COLLABORATION', 22, 0 UNION ALL
  SELECT 'A quick call is usually better than a long message thread.', 'COLLABORATION', 23, 0 UNION ALL
  SELECT 'I prefer collaborating through shared documents and tickets.', 'COLLABORATION', 24, 1 UNION ALL
  SELECT 'I enjoy switching between different types of tasks during the day.', 'WORKING_STYLE', 25, 0 UNION ALL
  SELECT 'Handling several projects at once keeps me engaged.', 'WORKING_STYLE', 26, 0 UNION ALL
  SELECT 'I prefer to focus deeply on a single topic for long periods.', 'WORKING_STYLE', 27, 1 UNION ALL
  SELECT 'Learning new skills is one of my main motivations at work.', 'MOTIVATION', 28, 0 UNION ALL
  SELECT 'I look for challenges that push me beyond what I already know.', 'MOTIVATION', 29, 0 UNION ALL
  SELECT 'Stability matters more to me than new challenges.', 'MOTIVATION', 30, 1
) AS q
WHERE @test_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM psychometric_questions WHERE test_id = @test_id);

-- Échelle de Likert (5 options) pour chaque question qui n'a pas encore d'options
INSERT INTO psychometric_answer_options (question_id, label, score, display_order)
SELECT q.id, o.label, o.score, o.ord
FROM psychometric_questions q
CROSS JOIN (
  SELECT 'Strongly disagree' AS label, 1 AS score, 1 AS ord UNION ALL
  SELECT 'Disagree', 2, 2 UNION ALL
  SELECT 'Neutral', 3, 3 UNION ALL
  SELECT 'Agree', 4, 4 UNION ALL
  SELECT 'Strongly agree', 5, 5
) AS o
WHERE q.test_id = @test_id
  AND NOT EXISTS (SELECT 1 FROM psychometric_answer_options x WHERE x.question_id = q.id);
