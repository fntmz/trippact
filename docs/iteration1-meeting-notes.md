# TripPact — Iteration 1 Meeting Notes

**Project:** TripPact — Collaborative Trip Planning Web Application  
**Iteration:** 1  
**Planning Meeting Date:** October 26, 2026  
**Meeting Platform:** Discord Voice Call  
**Team Members:** Jad, Tom, Tony, Joseph, Jake  
**Iteration Deadline:** November 2, 2026, 11:59:59 PM

## 1. Meeting Purpose

The team met through Discord to discuss the Iteration 1 project requirements, divide responsibilities, and establish an initial development plan.

The primary goal of Iteration 1 was to develop a functional version of TripPact that supports user registration, login, logout, role-based views, and basic trip room management.

The team agreed to divide responsibilities across frontend development, backend functionality, authentication, administration, database configuration, and deployment.

## 2. Task Distribution

### Jad — Authentication and User Management
- Create the user database model and `UserRepository`.
- Implement registration, login, and logout functionality.
- Support `ADMIN` and `USER` account roles.
- Redirect administrators to `/admin` and regular users to `/dashboard`.

### Tom — Frontend Development
- Implement login and registration HTML pages and custom CSS.
- Create the user dashboard with trip room creation, joining, and viewing features.
- Develop the room page displaying trip details, invitation codes, and members.
- Implement organizer-specific controls for editing destinations and deleting rooms, with regular members able to leave rooms.

### Tony — Trip Room Backend
- Create the `Room` model and `RoomRepository`.
- Implement endpoints for creating, joining, viewing, editing, deleting, and leaving trip rooms.
- Support room invitations through generated trip codes.
- Create the starter `Expense` model for a future iteration.

### Joseph — Administration and Documentation
- Implement `AdminController.java` and `admin.html`.
- Display registered users and active trip rooms for administrators.
- Implement administrator room deletion.
- Create the starter `PackingItem` model for Iteration 2.
- Maintain Iteration 1 meeting notes.

### Jake — Database, Deployment, and Testing
- Configure PostgreSQL for the application and Render deployment.
- Maintain Docker configuration.
- Set up a default administrator account.
- Develop initial JUnit tests for Iteration 1 functionality.

## 3. Iteration 1 Development Priorities

The team identified the following priorities:

1. Implement authentication and role-based access.
2. Develop the core trip room creation and joining features.
3. Integrate frontend templates with backend controllers.
4. Configure PostgreSQL and prepare deployment on Render.
5. Test the completed features and prepare the required documentation and demonstration.

The packing-list, expense-tracking, and external API features were deferred to later iterations.

## 4. Development and Integration Considerations

The division of work created several dependencies between team members.

- The frontend authentication pages depend on the authentication backend.
- The trip dashboard and room pages depend on the room controllers and database models.
- The administrative dashboard depends on user and room repositories.
- Database configuration and deployment depend on integrating the application's different components.

The team used Git branches and pull requests to coordinate individual contributions and prepare changes for integration.

## 5. Iteration 1 Retrospective

**Feedback date:** November 2, 2026  
**Source:** Team discussion on Discord

### What Went Well

- Main development responsibilities were divided across the five team members.
- Frontend and backend components were prepared for integration.
- Git branches and pull requests helped the team review individual changes before integration.

### Challenges Encountered

- Some implementation changes overlapped with other members' responsibilities.
- Differences in endpoint routes and form field names required adjustments during integration.
- Different authentication approaches created additional coordination work.
- Shared configuration and deployment files required coordination to avoid conflicting changes.

### Improvements for Iteration 2

- Agree on endpoint routes, database fields, and form field names before implementation begins.
- Communicate interface and architecture changes earlier.
- Keep pull requests focused on clearly defined tasks.
- Coordinate changes to shared files to reduce integration conflicts.

## 6. Retrospective Follow-Up Actions

The following actions are proposed based on the retrospective feedback:

- Establish shared naming conventions for routes and data fields before Iteration 2 development.
- Confirm ownership of shared configuration files.
- Communicate major architectural changes before implementation.
- Continue using pull requests for integration and review.
- Address integration issues earlier in the development cycle.

## 7. Conclusion

Iteration 1 focused on establishing the foundation of TripPact, including authentication, trip room management, administration, and deployment preparation.

The team identified opportunities to improve communication and integration consistency for Iteration 2, particularly regarding shared interfaces, authentication decisions, and file ownership.