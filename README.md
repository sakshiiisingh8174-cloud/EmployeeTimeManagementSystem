# Employee Time Management System

A simple Java-based console application for managing employee time and work-related records.

## Features

- HR login with password authentication
- Employee management
- Work log management
- Employee schedules
- Time-off request management
- Local data persistence using a serialized data file

## Technologies Used

- Java
- Java standard libraries
- File serialization for saving application data

## Project Structure

//text
EmployeeTimeManagementSystem/
├── Main.java
├── DataStore.java
├── Employee.java
├── Schedule.java
├── WorkLog.java
├── TimeOffRequest.java
└── README.md


## Requirements

- Java Development Kit (JDK) installed
- A terminal or Java IDE, such as Visual Studio Code or Eclipse

Check that Java is installed:

//bash
java -version
javac -version


## How to Run

1. Download or clone this repository.
2. Open a terminal in the project folder containing the `.java` files.
3. Compile all Java files:

   //bash
   javac *.java
   

4. Run the application:

   //bash
   java Main
   

## HR Login

- **Menu option:** `1` (HR Login)
- **Password:** `12345`

> For a real deployment, change the example password and use a secure authentication method.

## Data Storage

The application saves its data locally in "employee_time_data.ser". Keep this file if you want to preserve the saved data. If the application supports creating this file automatically, it will appear in the working directory after data is saved.

## Troubleshooting

- **Could not find or load main class Main`:** Make sure the terminal is in the folder containing `Main.java`, then run `javac *.java` followed by `java Main`.
- **`javac` is not recognized:** Install a JDK and configure your system's PATH.
- **Compilation errors:** Check that all required `.java` files are in the same project folder and that duplicate class definitions are not present.

## Future Improvements

- Add a graphical user interface
- Improve authentication and password storage
- Add database integration
- Add reports and export options

## Author

Name: Sakshi singh , outlook email- sakshi.25SCSE1010212@galgotiasuniversity.ac.in
Name : Tanya , outlook email - tanya.25SCSE1010115@galgotiasuniversity.ac.in
Name : varsha kashyap ,  outlook email - varsha.25SCSE1010125@galgotiasuniversity.ac.in