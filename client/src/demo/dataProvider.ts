// import fakeRestDataProvider from "ra-data-fakerest";
// import generateData from "data-generator-retail";
import simpleRestProvider from "ra-data-simple-rest";

// const data = generateData();
// export const dataProvider = fakeRestProvider(data, true, 500);
export const dataProvider = simpleRestProvider("http://localhost:8080/api");
