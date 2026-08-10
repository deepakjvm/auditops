import fakeRestDataProvider from "ra-data-fakerest";
import generateData from "data-generator-retail";
import simpleRestProvider from "ra-data-simple-rest";
import queryString from "query-string";
import { fetchUtils } from "ra-core";

const data = generateData();
// export const dataProvider = fakeRestDataProvider(data, true, 500);

const simpleProvider = simpleRestProvider("http://localhost:8080/api");
export const dataProvider = {
  ...simpleProvider,

  getList: async (resource: string, params) => {
    if (resource === "pendingAuditsClients") {
      const { page, perPage } = params.pagination || { page: 1, perPage: 10 };
      const { field, order } = params.sort || { field: "id", order: "ASC" };

      const rangeStart = (page - 1) * perPage;
      const rangeEnd = page * perPage - 1;

      const query: {
        sort: string;
        range: string;
        filter: string;
      } = {
        sort: JSON.stringify([field, order]),
        range: JSON.stringify([rangeStart, rangeEnd]),
        filter: JSON.stringify(params.filter),
      };

      const url = `http://localhost:8080/api/audits/groupByClient?${queryString.stringify(query)}`;
      const options = {
        headers: new Headers({
          Range: `${resource}=${rangeStart}-${rangeEnd}`,
        }),
      };

      return fetchUtils.fetchJson(url, options).then(({ headers, json }) => {
        if (!headers.has("Content-Range")) {
          throw new Error(
            `The Content-Range header is missing in the HTTP Response. The simple REST data provider expects responses for lists of resources to contain this header with the total number of results to build the pagination. If you are using CORS, did you declare Content-Range in the Access-Control-Expose-Headers header?`,
          );
        }
        return {
          data: json,
          total: parseInt(
            headers.get("content-range")!.split("/").pop() || "",
            10,
          ),
        };
      });
    }

    return simpleProvider.getList(resource, params);
  },
};
