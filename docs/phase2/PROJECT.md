# Resala Charity System — Project Info

## Objective

Build a robust, scalable, and maintainable software system for a non-profit
organization. The system streamlines operations by managing donations, volunteer
tracking, event organization, and beneficiary communication. Design patterns
ensure extensibility, reusability, and long-term maintainability.

## Key Objectives

- **Flexibility:** adapt to changing requirements and new features without extensive modifications.
- **Maintainability:** keep the codebase well-structured, easy to understand, and easy to maintain.
- **Reusability:** use design patterns to promote code reuse and reduce redundancy.

## System Components and Functionality

### Donation Management

- Track donor information, donation amounts, and donation types.
- Generate donation receipts and tax-related documents.
- Implement a flexible donation system for various methods (online, checks, in-kind).

### Volunteer Management

- Maintain a database of volunteer information, skills, and availability.
- Assign volunteers to tasks and events based on preferences and qualifications.
- Track volunteer hours and generate volunteer certificates.

### Event Management

- Create, manage, and track events (fundraisers, workshops, outreach programs).
- Handle event registration, ticketing, and attendance tracking.
- Send event reminders and communications to attendees.

### Beneficiary Management

- Store information about beneficiaries and their needs.
- Track the distribution of resources and services to beneficiaries.
- Monitor and evaluate the impact of programs on beneficiaries.

### Communication Module

- Facilitate communication between the organization, donors, volunteers, and beneficiaries.
- Send email notifications, SMS messages, and other forms of communication.
- Integrate with social media platforms for outreach and engagement.

## Design Patterns to be Used

- **Factory:** create objects of different types based on configuration or user input.
- **Observer:** notify interested parties when an object's state changes (e.g., new donation, event update).
- **Strategy:** define algorithms that can be interchanged at runtime (e.g., communication strategies).
- **Template Method:** define the skeleton of an algorithm, deferring some steps to subclasses.
- **Facade:** provide a unified interface to a set of interfaces in a subsystem.
- **All other design patterns taught in the lecture.**

## Project Deliverables

- **Class Diagrams:** detailed diagrams showing classes, attributes, and relationships.
- **Implementation Code:** well-structured, commented code that follows design patterns and best practices.
- **Client Basic Requirements:** extend the base requirements by collecting requirements from users.

## Evaluation Criteria

### Phase 1 — Last Lecture before Midterm

| Item                | Out of |
| ------------------- | ------ |
| Class diagram       | 2      |
| Strategy Pattern    | 1      |
| Observer Pattern    | 1      |
| Decorator Pattern   | 1      |
| Factory Pattern     | 0.5    |
| Singleton Pattern   | 0.5    |
| MVC                 | 2      |
| User Control Panel  | 1      |
| Client requirements | 0.5    |
| CRUD lookup tables  | 0.5    |
| **Total**           | **10** |

### Phase 2 — Last Lecture before Final Exam

| Item                    | Out of |
| ----------------------- | ------ |
| Command Pattern         | 1      |
| Adapter Pattern         | 1      |
| Facade Pattern          | 1      |
| Template Method Pattern | 1      |
| Iterator Pattern        | 1      |
| State Pattern           | 1      |
| Proxy Pattern           | 1      |
| Admin Pages             | 1      |
| Payment Module          | 2      |
| Core module management  | 2      |
| All system working      | 3      |
| **Total**               | **15** |
