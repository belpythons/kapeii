   SET DEFINE OFF

begin
   update kpi_target_t
      set row_level = 'SUB',
          updated_by = 'SYSTEM',
          updated_date = sysdate
    where target_name = 'Reactivation Project';

   delete from kpi_acl_target_t
    where target_name in ( 'Section Head, Engineering & Comm',
                           'Section Head, Constr & Pre-Com',
                           'Section Head, Project Service',
                           'Section Head, Prjct Hse & Qty' );

   delete from kpi_target_t
    where target_name in ( 'Section Head, Engineering & Comm',
                           'Section Head, Constr & Pre-Com',
                           'Section Head, Project Service',
                           'Section Head, Prjct Hse & Qty' );

   insert into kpi_target_t (
      kpi_year,
      target_name,
      row_level,
      parent_target,
      division,
      display_order,
      active,
      created_by,
      created_date
   )
      select distinct kpi_year,
                      'Engineering & Comm',
                      'SECTION',
                      'Reactivation Project',
                      'VICE PRESIDENT PRODUCTION',
                      162,
                      'Y',
                      'SYSTEM',
                      sysdate
        from kpi_target_t t
       where not exists (
         select 1
           from kpi_target_t sub
          where sub.kpi_year = t.kpi_year
            and sub.target_name = 'Engineering & Comm'
      );

   insert into kpi_target_t (
      kpi_year,
      target_name,
      row_level,
      parent_target,
      division,
      display_order,
      active,
      created_by,
      created_date
   )
      select distinct kpi_year,
                      'Constr & Pre-Com',
                      'SECTION',
                      'Reactivation Project',
                      'VICE PRESIDENT PRODUCTION',
                      164,
                      'Y',
                      'SYSTEM',
                      sysdate
        from kpi_target_t t
       where not exists (
         select 1
           from kpi_target_t sub
          where sub.kpi_year = t.kpi_year
            and sub.target_name = 'Constr & Pre-Com'
      );

   insert into kpi_target_t (
      kpi_year,
      target_name,
      row_level,
      parent_target,
      division,
      display_order,
      active,
      created_by,
      created_date
   )
      select distinct kpi_year,
                      'Project Service',
                      'SECTION',
                      'Reactivation Project',
                      'VICE PRESIDENT PRODUCTION',
                      166,
                      'Y',
                      'SYSTEM',
                      sysdate
        from kpi_target_t t
       where not exists (
         select 1
           from kpi_target_t sub
          where sub.kpi_year = t.kpi_year
            and sub.target_name = 'Project Service'
      );

   insert into kpi_target_t (
      kpi_year,
      target_name,
      row_level,
      parent_target,
      division,
      display_order,
      active,
      created_by,
      created_date
   )
      select distinct kpi_year,
                      'Prjct Hse & Qty',
                      'SECTION',
                      'Reactivation Project',
                      'VICE PRESIDENT PRODUCTION',
                      168,
                      'Y',
                      'SYSTEM',
                      sysdate
        from kpi_target_t t
       where not exists (
         select 1
           from kpi_target_t sub
          where sub.kpi_year = t.kpi_year
            and sub.target_name = 'Prjct Hse & Qty'
      );

   for target in (
      select 'Engineering & Comm' as name
        from dual
      union all
      select 'Constr & Pre-Com'
        from dual
      union all
      select 'Project Service'
        from dual
      union all
      select 'Prjct Hse & Qty'
        from dual
   ) loop
      insert into kpi_acl_target_t (
         username,
         kpi_year,
         target_name,
         can_upload,
         can_delete,
         active,
         created_by,
         created_date
      )
         select 'admin',
                t.kpi_year,
                t.target_name,
                'Y',
                'Y',
                'Y',
                'SYSTEM',
                sysdate
           from kpi_target_t t
          where t.target_name = target.name
            and t.active = 'Y'
            and not exists (
            select 1
              from kpi_acl_target_t a
             where a.username = 'admin'
               and a.kpi_year = t.kpi_year
               and a.target_name = t.target_name
         );
   end loop;
end;
/

commit;