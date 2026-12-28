INSERT INTO skills (canonical_name, category, verified) VALUES
    ('Python', 'Language', TRUE), ('JavaScript', 'Language', TRUE), ('C++', 'Language', TRUE),
    ('C#', 'Language', TRUE), ('Go', 'Language', TRUE), ('Kotlin', 'Language', TRUE),
    ('Rust', 'Language', TRUE), ('Ruby', 'Language', TRUE), ('HTML', 'Language', TRUE), ('CSS', 'Language', TRUE),
    ('Node.js', 'Framework', TRUE), ('Angular', 'Framework', TRUE), ('Vue.js', 'Framework', TRUE),
    ('Django', 'Framework', TRUE), ('.NET', 'Framework', TRUE), ('Ruby on Rails', 'Framework', TRUE),
    ('MySQL', 'Database', TRUE), ('MongoDB', 'Database', TRUE), ('Redis', 'Database', TRUE),
    ('AWS', 'Cloud', TRUE), ('Azure', 'Cloud', TRUE), ('Google Cloud', 'Cloud', TRUE),
    ('Kubernetes', 'Tool', TRUE), ('Terraform', 'Tool', TRUE), ('Kafka', 'Tool', TRUE), ('Linux', 'Tool', TRUE),
    ('REST APIs', 'Concept', TRUE), ('GraphQL', 'Concept', TRUE), ('CI/CD', 'Concept', TRUE),
    ('Unit testing', 'Concept', TRUE), ('Microservices', 'Concept', TRUE),
    ('Data structures and algorithms', 'Concept', TRUE);

INSERT INTO skill_aliases (alias, skill_id)
SELECT a.alias, s.id
FROM (VALUES
    ('postgres', 'PostgreSQL'), ('psql', 'PostgreSQL'), ('postgre sql', 'PostgreSQL'),
    ('js', 'JavaScript'), ('ts', 'TypeScript'), ('golang', 'Go'), ('cpp', 'C++'), ('c sharp', 'C#'),
    ('react.js', 'React'), ('reactjs', 'React'), ('node', 'Node.js'), ('nodejs', 'Node.js'),
    ('angularjs', 'Angular'), ('vue', 'Vue.js'), ('vuejs', 'Vue.js'), ('springboot', 'Spring Boot'),
    ('dotnet', '.NET'), ('rails', 'Ruby on Rails'), ('mongo', 'MongoDB'), ('k8s', 'Kubernetes'),
    ('amazon web services', 'AWS'), ('microsoft azure', 'Azure'), ('gcp', 'Google Cloud'),
    ('google cloud platform', 'Google Cloud'), ('apache kafka', 'Kafka'), ('html5', 'HTML'), ('css3', 'CSS'),
    ('rest', 'REST APIs'), ('rest api', 'REST APIs'), ('restful api', 'REST APIs'), ('restful apis', 'REST APIs'),
    ('ci/cd pipelines', 'CI/CD'), ('continuous integration', 'CI/CD'), ('unit tests', 'Unit testing'),
    ('microservice', 'Microservices'), ('data structures', 'Data structures and algorithms'),
    ('algorithms', 'Data structures and algorithms')
) AS a (alias, skill)
JOIN skills s ON s.canonical_name = a.skill;
