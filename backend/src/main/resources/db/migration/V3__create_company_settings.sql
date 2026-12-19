CREATE TABLE company_settings (
    id VARCHAR(40) PRIMARY KEY,
    company_name VARCHAR(160) NOT NULL,
    logo_storage_key VARCHAR(512),
    phone VARCHAR(40),
    email VARCHAR(255),
    website VARCHAR(255),
    default_disclaimer TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_by VARCHAR(40) REFERENCES users(id)
);

INSERT INTO company_settings (id, company_name, default_disclaimer)
VALUES (
    'cmp_01J00000000000000000000001',
    'Home Inspection Services',
    'This report is a visual, non-invasive inspection of the readily accessible systems and components of the property as they existed on the date of inspection. It is not a warranty, guarantee, or code-compliance inspection, and latent or concealed defects are outside the scope of this report.'
);
