import fakeRestDataProvider from "ra-data-fakerest";
import generateData from "data-generator-retail";
import simpleRestProvider from "ra-data-simple-rest";
import queryString from "query-string";
import { fetchUtils } from "ra-core";

const data = generateData();
// export const dataProvider = fakeRestDataProvider(data, true, 500);

export const apiUrl = process.env.NODE_ENV === "development" ? "http://localhost:8081/api" : "/api";

export const dataProvider = simpleRestProvider(apiUrl);
