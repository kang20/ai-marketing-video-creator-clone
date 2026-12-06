UPDATE credit_histories
   SET grant_type = CASE WHEN admin_account_id IS NULL THEN 'ORDER' ELSE 'MANUAL' END
 WHERE grant_type IS NULL;
