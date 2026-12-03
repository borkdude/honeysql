;; honey.sql compiled with squint: bb test:squint
(ns honey.squint-test
  (:require [clojure.test :as t :refer [deftest is testing]]
            [honey.sql :as sql]
            [honey.sql.helpers :as h]))

(deftest select-test
  (is (= ["SELECT a, b FROM foo WHERE id = ?" 1]
         (sql/format {:select [:a :b] :from [:foo] :where [:= :id 1]})))
  (is (= ["SELECT * FROM t WHERE (a = ?) AND ((b > ?) OR (c IS NULL))" 1 2]
         (sql/format {:select [:*] :from [:t]
                      :where [:and [:= :a 1] [:or [:> :b 2] [:= :c nil]]]})))
  (is (= ["SELECT * FROM t WHERE id IN (?, ?, ?)" 1 2 3]
         (sql/format {:select [:*] :from [:t] :where [:in :id [1 2 3]]})))
  (is (= ["SELECT a FROM t ORDER BY a DESC LIMIT ?" 10]
         (sql/format {:select [:a] :from [:t] :order-by [[:a :desc]] :limit 10}))))

(deftest entity-test
  (is (= ["SELECT user_id FROM Users"]
         (sql/format {:select [:user-id] :from [:Users]})))
  (is (= ["SELECT \"user-id\" FROM \"Users\""]
         (sql/format {:select [:user-id] :from [:Users]} {:quoted true})))
  (is (= ["SELECT a AS \"Foo-Bar\" FROM t"]
         (sql/format {:select [[:a :'Foo-Bar]] :from [:t]}))))

(deftest helpers-test
  (is (= ["SELECT a FROM t WHERE x < ?" 3]
         (sql/format (-> (h/select :a) (h/from :t) (h/where [:< :x 3]))))))

(deftest join-test
  (is (= ["SELECT u.name FROM users AS u INNER JOIN orders AS o ON u.id = o.uid"]
         (sql/format {:select [:u.name] :from [[:users :u]]
                      :join [[:orders :o] [:= :u.id :o.uid]]}))))

(deftest string-value-test
  (testing "[:lift s] formats a string as a parameter"
    (is (= ["SELECT * FROM t WHERE name = ?" "x"]
           (sql/format {:select [:*] :from [:t] :where [:= :name [:lift "x"]]})))
    (is (= ["INSERT INTO t (a, b) VALUES (?, ?)" 1 "x"]
           (sql/format {:insert-into :t :values [{:a 1 :b [:lift "x"]}]}))))
  (testing "a bare string formats as an entity"
    (is (= ["SELECT * FROM t WHERE name = x"]
           (sql/format {:select [:*] :from [:t] :where [:= :name "x"]}))))
  (testing "a bare string with a suspicious character throws"
    (is (thrown-with-msg? ExceptionInfo #"suspicious character"
          (sql/format {:select [:*] :from [:t] :where [:= :name "x; DROP TABLE t"]})))))

(deftest named-param-test
  (is (= ["SELECT username FROM users WHERE id = ?" "id"]
         (sql/format '{select username from users where (= id ?id)} {:params {:id "id"}})))
  (is (= ["SELECT * FROM t WHERE name = ?" "x"]
         (sql/format {:select [:*] :from [:t] :where [:= :name [:param :n]]} {:params {:n "x"}})))
  (is (= ["SELECT * FROM t WHERE id = $1" "x"]
         (sql/format {:select [:*] :from [:t] :where [:= :id :?id]}
                     {:params {:id "x"} :numbered true}))))

(deftest inline-test
  (is (= ["SELECT * FROM t WHERE id = 1"]
         (sql/format {:select [:*] :from [:t] :where [:= :id 1]} {:inline true}))))

(deftest dialect-test
  (is (= ["SELECT `a` FROM `t`"]
         (sql/format {:select [:a] :from [:t]} {:dialect :mysql}))))

(deftest statement-test
  (is (= ["WITH cte AS (SELECT * FROM t) SELECT * FROM cte"]
         (sql/format {:with [[:cte {:select [:*] :from [:t]}]] :select [:*] :from [:cte]})))
  (is (= ["SELECT * FROM t WHERE id IN (SELECT id FROM u)"]
         (sql/format {:select [:*] :from [:t] :where [:in :id {:select [:id] :from [:u]}]})))
  (is (= ["UPDATE t SET a = ? WHERE id = ?" 1 2]
         (sql/format {:update :t :set {:a 1} :where [:= :id 2]})))
  (is (= ["CREATE TABLE t (id INT NOT NULL)"]
         (sql/format {:create-table :t :with-columns [[:id :int [:not nil]]]}))))

(let [{:keys [fail error]} (t/run-tests 'honey.squint-test)]
  (when (pos? (+ fail error))
    (set! (.-exitCode js/process) 1)))
