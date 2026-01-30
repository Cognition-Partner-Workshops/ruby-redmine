# Redmine

Redmine is a flexible, open-source project management and issue tracking web application built with Ruby on Rails.

It provides teams with a comprehensive set of tools for managing projects, tracking issues, logging time, and collaborating through wikis and forums. Redmine supports multiple projects, role-based access control, Gantt charts, calendars, and integrates with various version control systems including Git, Subversion, Mercurial, and CVS.

## Table of Contents

- [Features](#features)
- [Requirements](#requirements)
- [Quick Start](#quick-start)
- [Project Structure](#project-structure)
- [Configuration](#configuration)
- [Running Tests](#running-tests)
- [Contributing](#contributing)
- [Documentation](#documentation)
- [License](#license)

## Features

Redmine offers a rich set of project management capabilities including multiple project support with hierarchical subprojects, flexible role-based access control, and customizable issue tracking with configurable workflows. The application provides time tracking functionality with detailed reporting, wiki pages for documentation with version control, and discussion forums for team collaboration.

Additional features include Gantt charts and calendar views for project scheduling, email notifications with configurable alerts, repository integration for browsing commits and linking changesets to issues, and support for custom fields across issues, projects, users, and time entries. Redmine also supports multiple languages with over 20 locales, two-factor authentication via TOTP, and an OAuth2 provider for API access.

## Requirements

Redmine requires Ruby version 3.2, 3.3, or 3.4. The application supports multiple database backends including MySQL 8, PostgreSQL 14, SQLite3, and SQL Server 2012. For production deployments, MySQL or PostgreSQL are recommended.

Optional dependencies include SCM binaries (git, svn, hg) for repository browsing, which must be available in your system PATH, and ImageMagick for exporting Gantt charts to PNG images.

Supported browsers include the current versions of Firefox, Safari, Chrome, Chromium, and Microsoft Edge.

## Quick Start

Clone the repository and navigate to the project directory:

```bash
git clone https://github.com/redmine/redmine.git
cd redmine
```

Copy the example database configuration and configure it for your environment:

```bash
cp config/database.yml.example config/database.yml
# Edit config/database.yml with your database credentials
```

Install the required Ruby gems:

```bash
bundle install --without development test
```

Generate a secret token for session management:

```bash
bundle exec rake generate_secret_token
```

Create the database schema and load default data:

```bash
bundle exec rake db:migrate RAILS_ENV=production
bundle exec rake redmine:load_default_data RAILS_ENV=production
```

Start the application server:

```bash
bundle exec rails server -e production
```

Access Redmine at `http://localhost:3000` and log in with the default administrator credentials (login: `admin`, password: `admin`). You will be prompted to change the password on first login.

## Project Structure

```
redmine/
├── app/                    # Rails application code
│   ├── controllers/        # Request handling
│   ├── models/             # Domain models and business logic
│   ├── views/              # ERB templates
│   ├── helpers/            # View helpers
│   └── assets/             # Stylesheets, JavaScript, images
├── config/                 # Application configuration
│   ├── locales/            # Internationalization files
│   └── database.yml        # Database configuration
├── db/                     # Database migrations and schema
├── lib/                    # Core libraries and extensions
│   └── redmine/            # Redmine-specific modules
├── plugins/                # Plugin directory
├── public/                 # Static files
├── test/                   # Test suite
├── themes/                 # Custom themes
└── doc/                    # Documentation files
```

## Configuration

After installation, copy the example configuration file and adjust settings as needed:

```bash
cp config/configuration.yml.example config/configuration.yml
```

This file contains SMTP settings for email delivery, attachment storage options, and other application-wide settings. For MySQL deployments with Redmine 5.1.1 or later, configure the transaction isolation level to READ COMMITTED in your database.yml:

```yaml
production:
  adapter: mysql2
  database: redmine
  host: localhost
  variables:
    transaction_isolation: "READ-COMMITTED"
```

Additional environment configuration can be set in `config/additional_environment.rb` by copying from the example file.

## Running Tests

Install development and test dependencies:

```bash
bundle install
```

Configure both development and test databases in `config/database.yml`, then run the test suite:

```bash
bundle exec rake test
```

Run specific test types:

```bash
bundle exec rake test:units      # Unit tests
bundle exec rake test:functionals # Controller tests
bundle exec rake test:integration # Integration tests
bundle exec rails test:system    # System tests (requires Chrome)
```

Run tests in parallel for faster execution:

```bash
PARALLEL_WORKERS=8 bundle exec rake test
```

For code style checking, run RuboCop:

```bash
bundle exec rubocop
```

## Contributing

Contributions to Redmine are welcome. Please note that the primary development of Redmine is conducted on the [official Redmine website](https://www.redmine.org/) rather than GitHub. For the best chance of having your contribution reviewed and merged, open an issue on the official website.

For more details on how to contribute, see the [Contribute](https://www.redmine.org/projects/redmine/wiki/Contribute) wiki page on the official website.

## Documentation

Detailed documentation is available in the `doc/` directory and on the official website:

- [Installation Guide](https://www.redmine.org/projects/redmine/wiki/RedmineInstall)
- [Upgrade Guide](https://www.redmine.org/projects/redmine/wiki/RedmineUpgrade)
- [Email Configuration](https://www.redmine.org/projects/redmine/wiki/EmailConfiguration)
- [Repository Integration](https://www.redmine.org/projects/redmine/wiki/RedmineRepositories)
- [LDAP Authentication](https://www.redmine.org/projects/redmine/wiki/RedmineLDAP)
- [Plugin Development](https://www.redmine.org/projects/redmine/wiki/Plugins)

## License

Redmine is released under the [GNU General Public License v2](https://www.gnu.org/licenses/old-licenses/gpl-2.0.en.html). See the [LICENSE.txt](LICENSE.txt) file for the full license text.

---

_Originally written and maintained by contributors and [Devin](https://devin.ai), with updates from the core team._
