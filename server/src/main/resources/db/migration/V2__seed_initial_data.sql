Insert Into stores (id,
  name,
  city,
  client) Values
(1, 'aaaaa', 'Hyderabad', 'Adidas'),
(2, 'bbbbb', 'Mumbai', 'Adidas'),
(3, 'ccccc', 'Hyderabad', 'Adidas'),
(4, 'ddddd', 'Chennai', 'Adidas'),
(5, 'eeeee', 'Kolkata', 'Adidas'),
(6, 'fffff', 'Mumbai ', 'Amul'),
(7, 'ggggg', 'Hyderabad', 'Amul'),
(8, 'hhhhh', 'Kolkata', 'Amul'),
(9, 'iiiii', 'Srinagar', 'Amul'),
(10, 'jjjjj', 'Chennai', 'Hyundai'),
(11, 'kkkkk', 'Kolkata', 'Hyundai'),
(12, 'lllll', 'Chennai', 'Hyundai'),
(13, 'mmmmm', 'Chennai', 'Hyundai'),
(14, 'nnnnn', 'Kolkata', 'Hyundai'),
(15, 'ooooo', 'Mumbai', 'Hyundai'),
(16, 'ppppp', 'Chennai', 'Sparks'),
(17, 'qqqqq', 'Hyderabad', 'Sparks'),
(18, 'rrrrr', 'Mumbai', 'Sparks'),
(19, 'sssss', 'Hyderabad', 'Sparks'),
(20, 'ttttt', 'Dehradun', 'Orient'),
(21, 'uuuuu', 'Mumbai', 'Orient'),
(22, 'vvvvv', 'Mumbai', 'Orient'),
(23, 'wwwww', 'Chennai', 'Orient'),
(24, 'xxxxx', 'Chennai', 'Orient'),
(25, 'yyyyy', 'Srinagar', 'Orient'),
(26, 'zzzzz', 'Srinagar', 'Orient');

ALTER TABLE stores
ALTER COLUMN id RESTART WITH 27;

Insert Into internal_employees (id,
  first_name,
  last_name,
  maiden_name,
  age,
  gender,
  email) Values
(1,'Emily','Johnson','Smith',29,'female','emily.johnson@x.dummyjson.com'),
(2,'Michael','Williams','',36,'male','michael.williams@x.dummyjson.com'),
(3,'Sophia','Brown','',43,'female','sophia.brown@x.dummyjson.com'),
(4,'James','Davis','',46,'male','james.davis@x.dummyjson.com'),
(5,'Emma','Miller','Johnson',31,'female','emma.miller@x.dummyjson.com'),
(6,'Olivia','Wilson','',23,'female','olivia.wilson@x.dummyjson.com'),
(7,'Alexander','Jones','',39,'male','alexander.jones@x.dummyjson.com'),
(8,'Ava','Taylor','',28,'female','ava.taylor@x.dummyjson.com'),
(9,'Ethan','Martinez','',34,'male','ethan.martinez@x.dummyjson.com'),
(10,'Isabella','Anderson','Davis',32,'female','isabella.anderson@x.dummyjson.com'),
(11,'Liam','Garcia','',30,'male','liam.garcia@x.dummyjson.com'),
(12,'Mia','Rodriguez','',25,'female','mia.rodriguez@x.dummyjson.com'),
(13,'Noah','Hernandez','',41,'male','noah.hernandez@x.dummyjson.com'),
(14,'Charlotte','Lopez','Martinez',37,'female','charlotte.lopez@x.dummyjson.com'),
(15,'William','Gonzalez','',33,'male','william.gonzalez@x.dummyjson.com');

ALTER TABLE internal_employees
ALTER COLUMN id RESTART WITH 16;

Insert Into vendors (id,
  name) Values
(1, 'Ghanshyam Enterprises'),
(2, 'Sukhdev Enterprises'),
(3, 'Nandijan Enterprises'),
(4, 'Smarttech Enterprises'),
(5, 'Facade Enterprises');

ALTER TABLE vendors
ALTER COLUMN id RESTART WITH 6;

Insert Into vendor_employees (vendor_id,
  name) Values
  (1, 'Premnath Vishwa'),
  (1, 'Shaktikanth Khakh'),
  (1, 'Dhanushyam Hirankashyap'),
  (2, 'Ramandas Birla'),
  (2, 'Raqt Bahishwar'),
  (2, 'Filji Das'),
  (2, 'Karam Singh'),
  (3, 'Manoj Yadav'),
  (3, 'Devesh Dutta'),
  (3, 'Eknath Attam'),
  (3, 'Bahi Barat'),
  (3, 'Girith Rath'),
  (4, 'Haven Goy'),
  (4, 'Ikhli Dutta'),
  (4, 'Ramnath Raman'),
  (5, 'Satyendra Prasad'),
  (5, 'Jolesh Jhummar'),
  (5, 'Sabnath Sathi'),
  (5, 'Topiyan Ji'),
  (5, 'Umarnath Unla'),
  (5, 'Vyakti Singh');

ALTER TABLE vendor_employees
ALTER COLUMN id RESTART WITH 22;
